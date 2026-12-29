package com.noob.music.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Fast direct InnerTube audio resolver (inspired by vivizzz007/vivi-music & mkr-music, GPL-3.0).
 * Sends a single lightweight `/youtubei/v1/player` JSON POST per client (ANDROID_VR, IOS) to
 * obtain cipher-free direct HTTPS audio URLs in ~300–600 ms without downloading the YouTube
 * watch page or JS player script. Returns the matching [userAgent] so ExoPlayer never triggers
 * a User-Agent mismatch 403 or throttle.
 *
 * Includes a short per-client cooldown after HTTP/bot errors so a flagged client doesn't stall
 * every subsequent song tap.
 */
internal object InnerTubeFallback {

    data class FallbackStream(
        val url: String,
        val extension: String,
        val kbps: Int,
        val contentLength: Long,
        val loudnessDb: Float?,
        val userAgent: String,
        val expiresInSeconds: Int,
    )

    private data class ClientProfile(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val osName: String? = null,
        val osVersion: String? = null,
        val deviceModel: String? = null,
    )

    private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 6_000
    private const val CLIENT_COOLDOWN_MS = 2L * 60L * 1000L // skip a failing client for 2 min
    private const val DEFAULT_TTL_SECONDS = 45 * 60
    private const val MIN_TTL_SECONDS = 5 * 60
    private const val MAX_TTL_SECONDS = 3 * 60 * 60

    private val CLIENTS = listOf(
        ClientProfile(
            clientName = "ANDROID_VR",
            clientVersion = "1.61.48",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            osName = "Android",
            osVersion = "12L",
            deviceModel = "Quest 3",
        ),
        ClientProfile(
            clientName = "IOS",
            clientVersion = "19.45.4",
            userAgent = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X)",
            osName = "iOS",
            osVersion = "18.1.0.22B83",
            deviceModel = "iPhone16,2",
        ),
    )

    private val clientCooldownUntil = ConcurrentHashMap<String, Long>()

    fun resolveAudio(videoId: String, quality: AudioQuality, preferM4a: Boolean): FallbackStream? {
        val now = System.currentTimeMillis()
        // Order healthy clients first, but still try cooled-down clients as last resort.
        val healthy = CLIENTS.filter { (clientCooldownUntil[it.clientName] ?: 0L) <= now }
        val cooled = CLIENTS.filter { (clientCooldownUntil[it.clientName] ?: 0L) > now }
        for (client in healthy + cooled) {
            val stream = try {
                queryClient(videoId, client, quality, preferM4a)
            } catch (_: Exception) {
                clientCooldownUntil[client.clientName] = System.currentTimeMillis() + CLIENT_COOLDOWN_MS
                null
            }
            if (stream != null) {
                clientCooldownUntil.remove(client.clientName)
                return stream
            }
        }
        return null
    }

    private fun queryClient(
        videoId: String,
        client: ClientProfile,
        quality: AudioQuality,
        preferM4a: Boolean,
    ): FallbackStream? {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", client.clientName)
                        put("clientVersion", client.clientVersion)
                        put("hl", "en")
                        put("gl", "US")
                        client.osName?.let { put("osName", it) }
                        client.osVersion?.let { put("osVersion", it) }
                        client.deviceModel?.let { put("deviceModel", it) }
                    },
                ),
            )
        }.toString()

        val conn = URL(PLAYER_URL).openConnection() as HttpURLConnection
        val body = try {
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("User-Agent", client.userAgent)
            conn.setRequestProperty("Origin", "https://www.youtube.com")
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val root = JSONObject(body)
        val playability = root.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (status != "OK") {
            val reason = playability?.optString("reason").orEmpty().lowercase()
            if (reason.contains("bot") || reason.contains("sign in")) {
                clientCooldownUntil[client.clientName] = System.currentTimeMillis() + CLIENT_COOLDOWN_MS
            }
            return null
        }

        val loudnessDb = root.optJSONObject("playerConfig")
            ?.optJSONObject("audioConfig")
            ?.takeIf { it.has("loudnessDb") }
            ?.optDouble("loudnessDb", Double.NaN)
            ?.takeIf { it.isFinite() }
            ?.toFloat()

        val streamingData = root.optJSONObject("streamingData") ?: return null
        val expiresIn = streamingData.optString("expiresInSeconds").toIntOrNull()
            ?.minus(60)
            ?.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
            ?: DEFAULT_TTL_SECONDS

        val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: return null
        val candidates = parseAudioCandidates(adaptive)
        if (candidates.isEmpty()) return null

        val pool = if (preferM4a) {
            candidates.filter { it.extension == "m4a" }.ifEmpty { candidates }
        } else {
            candidates
        }
        val cap = when (quality) {
            AudioQuality.High -> Int.MAX_VALUE
            AudioQuality.Standard -> 128
            AudioQuality.DataSaver -> 64
        }
        val fitting = pool.filter { it.kbps in 1..cap }
        val chosen = when {
            fitting.isNotEmpty() -> fitting.maxByOrNull { it.kbps }
            quality == AudioQuality.High -> pool.maxByOrNull { it.kbps }
            else -> pool.minByOrNull { if (it.kbps > 0) it.kbps else Int.MAX_VALUE }
        } ?: return null

        return FallbackStream(
            url = chosen.url,
            extension = chosen.extension,
            kbps = chosen.kbps,
            contentLength = chosen.contentLength,
            loudnessDb = loudnessDb,
            userAgent = client.userAgent,
            expiresInSeconds = expiresIn,
        )
    }

    private data class Candidate(
        val url: String,
        val extension: String,
        val kbps: Int,
        val contentLength: Long,
    )

    private fun parseAudioCandidates(formats: JSONArray): List<Candidate> {
        val out = ArrayList<Candidate>(formats.length())
        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType").lowercase()
            if (!mime.startsWith("audio/")) continue
            val url = f.optString("url").takeIf { it.startsWith("https://") } ?: continue
            val ext = when {
                mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                mime.contains("webm") || mime.contains("opus") -> "webm"
                else -> "m4a"
            }
            val rawBitrate = f.optInt("averageBitrate", 0).takeIf { it > 0 } ?: f.optInt("bitrate", 0)
            val kbps = if (rawBitrate > 1000) rawBitrate / 1000 else rawBitrate.coerceAtLeast(0)
            val contentLength = f.optString("contentLength").toLongOrNull() ?: -1L
            out += Candidate(url, ext, kbps, contentLength)
        }
        return out
    }
}
