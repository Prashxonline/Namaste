package com.noob.music.data

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import com.noob.music.playback.DownloadService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class DownloadStatus { Queued, Active, Failed }

/** Why a download stopped; the UI maps each to a sentence. */
enum class DownloadError { Network, WifiOnly, NoSpace, Unavailable }

/** One unfinished download. Finished ones leave this list and appear in [DownloadStore.songs]. */
data class DownloadItem(
    val videoId: String,
    val song: Song,
    val status: DownloadStatus,
    /** 0..1, or -1 while the size is not known yet. */
    val progress: Float = -1f,
    val error: DownloadError? = null,
)

/**
 * Download engine (F-111). A process-wide object, like PlaybackRuntime: the UI enqueues, the
 * [DownloadService] keeps the process alive and shows the notification, and the files end up in
 * [DownloadStore]. At most [PARALLEL] songs download at once; the rest wait as Queued.
 *
 * The audio is fetched with ranged requests of [CHUNK_BYTES] each. That keeps every request small
 * and is the pattern providers expect from a media client; if a server ignores the Range header
 * and answers with the whole file, the body is simply copied once.
 */
object DownloadCenter {

    private const val PARALLEL = 2
    private const val CHUNK_BYTES = 1_048_576L
    private const val TIMEOUT_MS = 20_000
    private const val MIN_VALID_BYTES = 10_000L
    private const val PROGRESS_MIN_INTERVAL_MS = 200L
    private const val PROGRESS_MIN_STEP = 0.01f
    private const val MIN_HD_COVER_BYTES = 5_000
    private const val MAX_CHUNK_RETRIES = 2
    private const val RETRY_BASE_MS = 700L
    private const val USER_AGENT = OnlineRepository.USER_AGENT

    @Volatile
    private var lastAppContext: Context? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(PARALLEL)
    private val jobs = HashMap<String, Job>()

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())

    /** Queued, active and failed downloads in the order they were requested. */
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    /**
     * Queues [song]. Returns false when it cannot be downloaded (no video id) or is already saved
     * or already in the queue.
     */
    fun enqueue(context: Context, song: Song): Boolean {
        val app = context.applicationContext
        lastAppContext = app
        val videoId = song.videoId ?: return false
        // Songs of the owner's own server are already theirs; the downloader only knows YouTube.
        if (com.noob.music.data.Subsonic.isServerSong(videoId)) return false
        if (DownloadStore.get(app).isDownloaded(videoId)) return false
        synchronized(jobs) {
            val existing = _items.value.firstOrNull { it.videoId == videoId }
            if (existing != null && existing.status != DownloadStatus.Failed) return false
            if (jobs.containsKey(videoId)) return false
            _items.update { list ->
                list.filterNot { it.videoId == videoId } +
                    DownloadItem(videoId, song, DownloadStatus.Queued)
            }
            jobs[videoId] = scope.launch { run(app, song, videoId) }
        }
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        }
        return true
    }

    /** Stops one queued/active/failed download and forgets it; the partial file is deleted. */
    fun cancel(videoId: String) {
        synchronized(jobs) { jobs.remove(videoId)?.cancel() }
        _items.update { list -> list.filterNot { it.videoId == videoId } }
        lastAppContext?.let { app ->
            val dir = DownloadStore.get(app).dir
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("$videoId.") && f.name.endsWith(DownloadStore.PART_SUFFIX)) f.delete()
            }
        }
    }

    fun cancelAll() {
        synchronized(jobs) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
        _items.value = emptyList()
    }

    /** True while something is still queued or running (failed items do not count). */
    fun isBusy(): Boolean = _items.value.any { it.status != DownloadStatus.Failed }

    // ---- Job ----

    private suspend fun run(app: Context, song: Song, videoId: String) {
        val store = DownloadStore.get(app)
        var part: File? = null
        try {
            gate.withPermit {
                setState(videoId, DownloadStatus.Active, -1f, null)
                val settings = SettingsStore(app).load()
                if (settings.downloadWifiOnly && !onUnmeteredNetwork(app)) {
                    throw DownloadFailure(DownloadError.WifiOnly)
                }
                val repo = OnlineRepository(app)
                var stream = resolveDownloadWithRetry(repo, videoId, settings.downloadQuality)
                if (stream.contentLength > 0 && store.freeBytes() in 1 until (stream.contentLength * 11 / 10)) {
                    throw DownloadFailure(DownloadError.NoSpace)
                }
                var target = store.partFile(videoId, stream.extension)
                part = target
                val progressGate = ProgressGate()
                try {
                    fetch(stream.url, target, stream.contentLength) { fraction ->
                        if (progressGate.shouldPublish(fraction)) setState(videoId, DownloadStatus.Active, fraction, null)
                    }
                } catch (e: HttpStatusException) {
                    if (e.code == 403 || e.code == 410) {
                        // Stream url expired or was rejected by CDN: re-resolve once and retry fresh.
                        target.delete()
                        OnlineRepository.invalidateCachedUrl(videoId)
                        stream = resolveDownloadWithRetry(repo, videoId, settings.downloadQuality)
                        target = store.partFile(videoId, stream.extension)
                        part = target
                        fetch(stream.url, target, stream.contentLength) { fraction ->
                            if (progressGate.shouldPublish(fraction)) setState(videoId, DownloadStatus.Active, fraction, null)
                        }
                    } else {
                        throw e
                    }
                }
                // Validate file size BEFORE committing to DownloadStore so corrupt stubs never enter index.json.
                if (target.length() < MIN_VALID_BYTES) {
                    throw DownloadFailure(DownloadError.Network)
                }
                val hasCover = fetchCover(song, store.coverFile(videoId))
                store.commit(song, target, stream.extension, stream.formatLabel, hasCover)
                    ?: throw DownloadFailure(DownloadError.NoSpace)
                if (settings.downloadLimitMb > 0) {
                    store.trimTo(settings.downloadLimitMb * 1024L * 1024L, videoId)
                }
            }
            _items.update { list -> list.filterNot { it.videoId == videoId } }
        } catch (e: CancellationException) {
            // Keep .part on process cancellation so the next retry resumes from where it stopped;
            // explicit cancel() cleans up the .part file.
            throw e
        } catch (e: DownloadFailure) {
            if (e.error == DownloadError.Unavailable || e.error == DownloadError.NoSpace) {
                part?.delete()
            }
            setState(videoId, DownloadStatus.Failed, -1f, e.error)
        } catch (e: Exception) {
            part?.delete()
            val full = e.message.orEmpty().contains("ENOSPC", ignoreCase = true) ||
                e.message.orEmpty().contains("No space", ignoreCase = true)
            setState(videoId, DownloadStatus.Failed, -1f, if (full) DownloadError.NoSpace else DownloadError.Network)
        } finally {
            synchronized(jobs) { jobs.remove(videoId) }
        }
    }

    private class DownloadFailure(val error: DownloadError) : Exception()
    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    private suspend fun resolveDownloadWithRetry(
        repo: OnlineRepository,
        videoId: String,
        quality: AudioQuality,
    ): OnlineRepository.DownloadStream {
        var lastError: Throwable? = null
        for (attempt in 0..1) {
            try {
                return repo.resolveForDownload(videoId, quality)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OnlineRepository.NoStreamException) {
                throw DownloadFailure(DownloadError.Unavailable)
            } catch (e: IOException) {
                lastError = e
                if (attempt == 0) delay(RETRY_BASE_MS)
            } catch (e: Exception) {
                lastError = e
                break
            }
        }
        throw DownloadFailure(
            if (lastError is IOException) DownloadError.Network else DownloadError.Unavailable,
        )
    }

    private fun setState(videoId: String, status: DownloadStatus, progress: Float, error: DownloadError?) {
        _items.update { list ->
            list.map { if (it.videoId == videoId) it.copy(status = status, progress = progress, error = error) else it }
        }
    }

    /**
     * Lag fix: the byte loop reports after every 32 KB read, which on a fast link is hundreds of
     * state changes per second per download. Each one re-ran the combine pipeline and recomposed the
     * root screen. The UI only needs a smooth bar, so a change is published at most every
     * [PROGRESS_MIN_INTERVAL_MS] and only when it moved by at least [PROGRESS_MIN_STEP] (0..1).
     * The first and last values always pass.
     */
    private class ProgressGate {
        private var lastNs = 0L
        private var lastValue = -1f

        fun shouldPublish(fraction: Float): Boolean {
            val now = System.nanoTime()
            val first = lastValue < 0f
            val done = fraction >= 1f
            val moved = fraction - lastValue >= PROGRESS_MIN_STEP
            val due = now - lastNs >= PROGRESS_MIN_INTERVAL_MS * 1_000_000L
            if (first || done || (moved && due)) {
                lastNs = now
                lastValue = fraction
                return true
            }
            return false
        }
    }

    // ---- Network ----

    private fun onUnmeteredNetwork(app: Context): Boolean {
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val caps = manager.getNetworkCapabilities(manager.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private suspend fun fetch(
        url: String,
        target: File,
        knownTotal: Long,
        onProgress: (Float) -> Unit,
    ) {
        var offset = if (target.exists() && target.length() > 0L) target.length() else 0L
        if (knownTotal > 0L && offset > knownTotal) {
            target.delete()
            offset = 0L
        }
        var total = knownTotal
        var confirmedServerTotal = -1L
        if (offset > 0L && knownTotal > 0L) {
            onProgress((offset.toFloat() / knownTotal).coerceIn(0f, 1f))
        }
        var out = FileOutputStream(target, /* append = */ offset > 0L)
        try {
            val buffer = ByteArray(32 * 1024)
            var retries = 0
            while (true) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val end = if (total > 0) minOf(offset + CHUNK_BYTES, total) - 1 else offset + CHUNK_BYTES - 1
                val conn = URL(url).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = TIMEOUT_MS
                    conn.readTimeout = TIMEOUT_MS
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", USER_AGENT)
                    conn.setRequestProperty("Range", "bytes=$offset-$end")
                    val code = conn.responseCode
                    when (code) {
                        HttpURLConnection.HTTP_PARTIAL -> {
                            retries = 0
                            val rangeTotal = conn.getHeaderField("Content-Range")
                                ?.substringAfterLast('/')?.trim()?.toLongOrNull()
                            if (rangeTotal != null && rangeTotal > 0) {
                                total = rangeTotal
                                confirmedServerTotal = rangeTotal
                            }
                            val requested = end - offset + 1
                            var got = 0L
                            conn.inputStream.use { input ->
                                while (true) {
                                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    out.write(buffer, 0, n)
                                    got += n
                                    offset += n
                                    if (total > 0) {
                                        onProgress((offset.toFloat() / total).coerceIn(0f, 1f))
                                    }
                                }
                            }
                            if (got == 0L) throw IOException("Empty range response")
                            // A short answer means the end of the file was reached.
                            if (got < requested && confirmedServerTotal <= 0) break
                            if (total > 0 && offset >= total) break
                        }
                        HttpURLConnection.HTTP_OK -> {
                            // Server ignored Range and returned the full body: restart cleanly from byte 0.
                            if (offset != 0L) {
                                out.close()
                                target.delete()
                                offset = 0L
                                out = FileOutputStream(target, false)
                            }
                            retries = 0
                            val length = conn.contentLengthLong
                            if (length > 0) confirmedServerTotal = length
                            conn.inputStream.use { input ->
                                while (true) {
                                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    out.write(buffer, 0, n)
                                    offset += n
                                    if (length > 0) onProgress((offset.toFloat() / length).coerceIn(0f, 1f))
                                }
                            }
                            total = offset
                            break
                        }
                        416 -> break // range past the end: everything was already written
                        429, 500, 502, 503, 504 -> {
                            if (retries < MAX_CHUNK_RETRIES) {
                                retries++
                                delay(RETRY_BASE_MS * retries)
                                continue
                            }
                            throw HttpStatusException(code)
                        }
                        else -> throw HttpStatusException(code)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpStatusException) {
                    throw e
                } catch (e: IOException) {
                    if (retries < MAX_CHUNK_RETRIES) {
                        retries++
                        delay(RETRY_BASE_MS * retries)
                        continue
                    }
                    throw e
                } finally {
                    conn.disconnect()
                }
            }
            out.flush()
        } finally {
            runCatching { out.close() }
        }
        // Check against server-confirmed size (not stale extractor metadata which can differ slightly).
        if (offset < MIN_VALID_BYTES || (confirmedServerTotal > 0 && offset < confirmedServerTotal)) {
            throw IOException("Incomplete download: $offset of $confirmedServerTotal bytes")
        }
        onProgress(1f)
    }

    /**
     * Saves the best available cover next to the audio so artwork works offline and is sharp:
     * high-resolution candidates first ([ArtworkUrls]), the original thumbnail last. A candidate
     * counts only when it answers 200 and is a real image (not a tiny placeholder). Best effort.
     */
    private fun fetchCover(song: Song, target: File): Boolean {
        val uri = song.thumbUri ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        for (candidate in ArtworkUrls.candidates(uri.toString(), song.videoId)) {
            val minBytes = if (candidate == uri.toString()) 200 else MIN_HD_COVER_BYTES
            if (downloadImage(candidate, target, minBytes)) return true
        }
        return false
    }

    private fun downloadImage(url: String, target: File, minBytes: Int): Boolean = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                false
            } else {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.size < minBytes) {
                    false
                } else {
                    target.writeBytes(bytes)
                    true
                }
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        false
    }
}
