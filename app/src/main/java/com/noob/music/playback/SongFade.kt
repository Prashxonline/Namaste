package com.noob.music.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import com.noob.music.data.SettingsStore

/**
 * F-219: "Fade between songs". The song fades out over its last seconds and the next one fades in, so changes
 * are not abrupt. This is a fade through silence, not an overlap: a true crossfade needs two players running
 * at once, which this app does not do (background playback reliability, see F-10). Only runs when the owner set
 * a length above 0, never fights the sleep-timer fade, and never touches the last song of the queue.
 */
class SongFade(context: Context, private val player: Player) {

    private val settings = SettingsStore(context.applicationContext)
    private val handler = Handler(Looper.getMainLooper())

    private var fadeMs = 0L
    private var readAt = 0L
    private var applied = false

    private val playListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                readAt = 0L
                handler.removeCallbacks(tick)
                handler.post(tick)
            } else {
                handler.removeCallbacks(tick)
                release()
            }
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val keepTicking = step()
            if (keepTicking) {
                handler.postDelayed(this, TICK_MS)
            }
        }
    }

    fun start() {
        player.addListener(playListener)
        if (player.isPlaying) {
            readAt = 0L
            handler.post(tick)
        }
    }

    fun stop() {
        player.removeListener(playListener)
        handler.removeCallbacks(tick)
        release()
    }

    private fun step(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - readAt > 2_000L) {
            fadeMs = settings.load().fadeSeconds * 1_000L
            readAt = now
        }
        if (fadeMs <= 0L || !player.isPlaying || PlaybackRuntime.sleep.value.mode == SleepMode.Timer) {
            release()
            return false
        }
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration < fadeMs * 4) {
            release()
            return true
        }
        val position = player.currentPosition
        val remaining = duration - position
        val fadingOut = remaining < fadeMs && player.hasNextMediaItem() && player.repeatMode != Player.REPEAT_MODE_ONE
        val half = fadeMs / 2
        val fadeFactor = when {
            fadingOut -> remaining.toFloat() / fadeMs
            position < half -> position.toFloat() / half
            else -> 1f
        }.coerceIn(0f, 1f)
        if (fadeFactor < 1f || applied) {
            player.volume = fadeFactor * PlaybackRuntime.currentVolumeScale
            applied = fadeFactor < 1f
        }
        return true
    }

    private fun release() {
        if (applied) {
            player.volume = PlaybackRuntime.currentVolumeScale
            applied = false
        }
    }

    private companion object {
        const val TICK_MS = 120L
    }
}
