package com.noob.music.playback

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.noob.music.data.DownloadCenter
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.noob.music.MainActivity
import com.noob.music.data.ONLINE_SCHEME
import com.noob.music.data.OnlineRepository
import com.noob.music.data.DownloadStore
import com.noob.music.data.PlaybackStore
import com.noob.music.data.effectiveStreamQuality
import com.noob.music.data.SettingsStore

/**
 * Owns the player. The UI only talks to it through a MediaController, so playback,
 * the notification, the lock screen and headset buttons keep working without the UI.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private var scrobbler: Scrobbler? = null
    private var songFade: SongFade? = null
    private var streamCache: SimpleCache? = null
    private var artworkLoader: ArtworkBitmapLoader? = null
    private lateinit var store: PlaybackStore
    private lateinit var onlineRepo: OnlineRepository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prefetchJob: Job? = null

    /** Queue ids are only rebuilt when the timeline changes; saving otherwise reuses this. */
    private var cachedIds: List<Long> = emptyList()

    /** When the player last paused because headphones / Bluetooth dropped; 0 = not recently. */
    private var noisyPauseAt = 0L

    private val noisyListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                noisyPauseAt = System.currentTimeMillis()
            } else if (playWhenReady) {
                noisyPauseAt = 0L
            }
        }
    }

    /** "Resume when headphones reconnect": only shortly after they dropped, so it never surprises. */
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            val player = mediaSession?.player ?: return
            val output = addedDevices.any { it.isSink && it.type in RESUME_DEVICE_TYPES }
            if (!output || noisyPauseAt == 0L) return
            if (System.currentTimeMillis() - noisyPauseAt > RESUME_WINDOW_MS) return
            if (!SettingsStore(this@PlaybackService).load().resumeOnConnect) return
            if (player.mediaItemCount > 0 && !player.playWhenReady) {
                noisyPauseAt = 0L
                player.play()
            }
        }
    }

    /** Track which media item already got a fresh-URL retry so flaky/expired streams recover once. */
    private var retriedMediaId: String? = null

    private val retryListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                retriedMediaId = null
                retryingMediaId = null
                applyLoudnessForCurrent(mediaSession?.player?.currentMediaItem)
            }
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            if (mediaItem?.mediaId != retriedMediaId) {
                retriedMediaId = null
                retryingMediaId = null
            }
            applyLoudnessForCurrent(mediaItem)
            prefetchNextTracks()
        }

        private fun prefetchNextTracks() {
            val player = mediaSession?.player ?: return
            prefetchJob?.cancel()
            val timeline = player.currentTimeline
            val nextIdx = player.nextMediaItemIndex
            if (nextIdx == C.INDEX_UNSET) return
            val effectiveRepeat = if (player.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else player.repeatMode
            val lookaheadIdx = timeline.getNextWindowIndex(nextIdx, effectiveRepeat, player.shuffleModeEnabled)
            val targets = listOf(nextIdx, lookaheadIdx)
                .filter { it != C.INDEX_UNSET && it != player.currentMediaItemIndex }
                .mapNotNull { idx ->
                    val uri = player.getMediaItemAt(idx).localConfiguration?.uri ?: return@mapNotNull null
                    if (uri.scheme != ONLINE_SCHEME) return@mapNotNull null
                    uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() && !com.noob.music.data.Subsonic.isServerSong(it) }
                }
                .distinct()
            if (targets.isEmpty()) return
            val downloads = DownloadStore.get(this@PlaybackService)
            val quality = SettingsStore(this@PlaybackService).load().effectiveStreamQuality(this@PlaybackService)
            prefetchJob = serviceScope.launch {
                for (videoId in targets) {
                    if (downloads.isDownloaded(videoId)) continue
                    onlineRepo.prefetch(videoId, quality)
                }
            }
        }

        private fun applyLoudnessForCurrent(item: androidx.media3.common.MediaItem?) {
            val uri = item?.localConfiguration?.uri
            val videoId = if (uri?.scheme == ONLINE_SCHEME) {
                uri.pathSegments.firstOrNull()?.takeIf { !com.noob.music.data.Subsonic.isServerSong(it) }
            } else {
                null
            }
            PlaybackRuntime.applyTrackLoudness(videoId?.let { OnlineRepository.loudnessFor(it) })
        }

        override fun onPlayerError(error: PlaybackException) {
            val player = mediaSession?.player ?: return
            val item = player.currentMediaItem ?: return
            val uri = item.localConfiguration?.uri ?: return
            if (uri.scheme != ONLINE_SCHEME) return
            val videoId = uri.pathSegments.firstOrNull().orEmpty()
            if (videoId.isBlank() || com.noob.music.data.Subsonic.isServerSong(videoId)) return
            if (retriedMediaId == item.mediaId) return
            // First failure for this online track: drop cached URL + cached audio bytes and retry once in place.
            retriedMediaId = item.mediaId
            retryingMediaId = item.mediaId
            OnlineRepository.invalidateCachedUrl(videoId)
            val quality = SettingsStore(this@PlaybackService).load().effectiveStreamQuality(this@PlaybackService)
            val cacheKey = "yt:$videoId/${quality.name}"
            // Remove the corrupt/stale cache entry synchronously before prepare() so the retry won't re-read it.
            runCatching { streamCache?.removeResource(cacheKey) }
            val resumeAt = player.currentPosition.coerceAtLeast(0L)
            player.seekTo(player.currentMediaItemIndex, resumeAt)
            player.prepare()
            player.play()
        }
    }

    /** Keeps the notification's repeat icon in sync with the player, including UI-side changes. */
    private val notificationListener = object : Player.Listener {
        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaSession?.setCustomLayout(PlaybackNotification.layout(this@PlaybackService, repeatMode))
        }
    }

    private val saveListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
                cachedIds = idsOf(player)
            }
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                    Player.EVENT_TIMELINE_CHANGED,
                )
            ) {
                pushWidget(player)
            }
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                )
            ) {
                saveState(player)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = PlaybackStore(this)
        val online = OnlineRepository(this)
        onlineRepo = online

        // 128 MB LRU disk cache for streamed online audio (inspired by mkr-music, GPL-3.0).
        // Replay and seek-back start immediately from disk instead of re-downloading.
        val cacheDir = File(cacheDir, "stream_cache").apply { mkdirs() }
        val cache = runCatching {
            SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(STREAM_CACHE_MAX_BYTES),
                StandaloneDatabaseProvider(this),
            )
        }.getOrNull()
        streamCache = cache

        // Online songs carry a noobmusic-yt:// marker uri. Right before any load the resolver turns it
        // into the downloaded file when one exists (offline playback), else into a live stream url
        // with the exact client User-Agent headers that minted it (prevents 403/throttling).
        val downloads = DownloadStore.get(this)
        val settingsStore = SettingsStore(this)
        val resolver = ResolvingDataSource.Resolver { spec ->
            if (spec.uri.scheme == ONLINE_SCHEME) {
                val videoId = spec.uri.pathSegments.firstOrNull().orEmpty()
                val local = downloads.fileFor(videoId)
                if (local != null) {
                    spec.buildUpon().setUri(Uri.fromFile(local)).build()
                } else if (com.noob.music.data.Subsonic.isServerSong(videoId)) {
                    val account = com.noob.music.data.AccountStore(this)
                    val target = Uri.parse(
                        com.noob.music.data.Subsonic.streamUrl(
                            com.noob.music.data.SubsonicServer(account.subsonicUrl, account.subsonicUser, account.subsonicPassword),
                            videoId.removePrefix(com.noob.music.data.Subsonic.ID_PREFIX),
                        ),
                    )
                    spec.buildUpon().setUri(target).build()
                } else {
                    val quality = settingsStore.load().effectiveStreamQuality(this)
                    val cacheKey = "yt:$videoId/${quality.name}"
                    // Instant 0 ms replay: if SimpleCache already holds the entire audio, skip network resolve completely.
                    val fullyCached = cache != null && isFullyCached(cache, cacheKey)
                    if (fullyCached) {
                        spec.buildUpon()
                            .setUri(Uri.parse("https://cached.local/$videoId"))
                            .setKey(cacheKey)
                            .build()
                    } else {
                        val resolved = online.resolveWithHeadersBlocking(videoId, quality)
                        val headers = if (resolved.requestHeaders.isNotEmpty()) {
                            spec.httpRequestHeaders + resolved.requestHeaders
                        } else {
                            spec.httpRequestHeaders
                        }
                        spec.buildUpon()
                            .setUri(Uri.parse(resolved.url))
                            .setKey(cacheKey)
                            .setHttpRequestHeaders(headers)
                            .build()
                    }
                }
            } else {
                spec
            }
        }
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(OnlineRepository.USER_AGENT)
            .setConnectTimeoutMs(STREAM_TIMEOUT_MS)
            .setReadTimeoutMs(STREAM_TIMEOUT_MS)
            .setAllowCrossProtocolRedirects(false)
        val httpOrCache: androidx.media3.datasource.DataSource.Factory = if (cache != null) {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(http)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            http
        }
        val dataSourceFactory = ResolvingDataSource.Factory(DefaultDataSource.Factory(this, httpOrCache), resolver)

        // Fast-start LoadControl: start audio after 600 ms buffered instead of Media3's default 2.5 s.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 600,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500,
            )
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        // Shuffle is done by reordering the queue itself (PlayerConnection), so the player must
        // never pick its own random order: what the queue shows is exactly what plays.
        player.setShuffleOrder(androidx.media3.exoplayer.source.ShuffleOrder.UnshuffledShuffleOrder(0))
        player.addListener(saveListener)
        player.addListener(noisyListener)
        player.addListener(notificationListener)
        player.addListener(retryListener)
        (getSystemService(AUDIO_SERVICE) as AudioManager)
            .registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        PlaybackRuntime.attach(this, player)
        scrobbler = Scrobbler(this, player).also { it.start() }
        songFade = SongFade(this, player).also { it.start() }

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        // "Previous" always goes to the previous song (restart only when there is none), instead of
        // Media3's default of restarting the current song when it has played for more than 3 s.
        val sessionPlayer = object : ForwardingPlayer(player) {
            override fun seekToPrevious() {
                if (hasPreviousMediaItem()) seekToPreviousMediaItem() else seekTo(0L)
            }
        }

        // F-222: a library session, so Android Auto and car screens can browse recent songs, favourites and playlists.
        val tree = LibraryTree(this, ::killApp)
        libraryTree = tree
        val loader = ArtworkBitmapLoader(this)
        artworkLoader = loader
        mediaSession = MediaLibrarySession.Builder(this, sessionPlayer, tree)
            .setBitmapLoader(loader)
            .setSessionActivity(openApp)
            .setCustomLayout(PlaybackNotification.layout(this, player.repeatMode))
            .build()

        // Playback can start while the app is in the background (headphones reconnecting, an alarm, a
        // call ending). Android 12+ may then refuse the foreground service; this must never crash the app.
        setMediaNotificationProvider(SafeNotificationProvider(this))
        setListener(object : MediaSessionService.Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                android.util.Log.w("PlaybackService", "Foreground service start not allowed; playback continues without it")
            }
        })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    private var libraryTree: LibraryTree? = null

    override fun onDestroy() {
        prefetchJob?.cancel()
        prefetchJob = null
        serviceScope.cancel()
        (getSystemService(AUDIO_SERVICE) as? AudioManager)?.unregisterAudioDeviceCallback(deviceCallback)
        scrobbler?.stop()
        songFade?.stop()
        scrobbler = null
        songFade = null
        libraryTree?.release()
        libraryTree = null
        mediaSession?.run {
            player.removeListener(noisyListener)
            player.removeListener(notificationListener)
            player.removeListener(retryListener)
            saveState(player)
            PlaybackRuntime.detach()
            player.removeListener(saveListener)
            player.release()
            release()
        }
        artworkLoader?.release()
        artworkLoader = null
        mediaSession = null
        runCatching { streamCache?.release() }
        streamCache = null
        super.onDestroy()
    }

    /** F-202: tells the home-screen widget what is playing (nothing when the queue is empty). */
    private fun pushWidget(player: Player) {
        val item = player.currentMediaItem
        val meta = item?.mediaMetadata
        NowPlayingWidget.push(
            this,
            title = meta?.title?.toString().orEmpty(),
            artist = meta?.artist?.toString().orEmpty(),
            artworkUri = meta?.artworkUri?.toString(),
            playing = player.isPlaying,
        )
    }

    private fun isFullyCached(cache: SimpleCache, key: String): Boolean = runCatching {
        val len = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        len > 0L && cache.getCachedBytes(key, 0L, len) >= len
    }.getOrDefault(false)

    private fun idsOf(player: Player): List<Long> =
        (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).mediaId.toLongOrNull()
        }

    /**
     * The notification's X button: stop playback and clear the queue. Only kills the process when
     * no downloads are active so in-flight downloads are never silently wiped out.
     */
    private fun killApp() {
        mediaSession?.player?.run {
            stop()
            clearMediaItems()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (DownloadCenter.isBusy()) return
        // Remove the task from recents too, so this behaves like a force stop rather than a pause.
        runCatching {
            (getSystemService(ACTIVITY_SERVICE) as ActivityManager).appTasks.forEach { it.finishAndRemoveTask() }
        }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        // Give Media3 a moment to take the notification down before the process disappears.
        Handler(Looper.getMainLooper()).postDelayed(
            { Process.killProcess(Process.myPid()) },
            KILL_DELAY_MS,
        )
    }

    private fun saveState(player: Player) {
        if (player.mediaItemCount == 0) {
            store.save(emptyList(), -1L, 0L, player.shuffleModeEnabled, player.repeatMode)
            return
        }
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
        store.save(
            ids = cachedIds,
            currentId = currentId,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
        )
    }

    companion object {
        /** Set briefly by [retryListener] so UI skip logic waits for the single fresh-URL retry. */
        @Volatile
        internal var retryingMediaId: String? = null

        private const val STREAM_TIMEOUT_MS = 10_000
        private const val STREAM_CACHE_MAX_BYTES = 128L * 1024L * 1024L
        private const val KILL_DELAY_MS = 400L
        private const val RESUME_WINDOW_MS = 10 * 60 * 1000L
        private val RESUME_DEVICE_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
    }
}
