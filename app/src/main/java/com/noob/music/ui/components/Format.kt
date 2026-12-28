package com.noob.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.noob.music.R
import java.util.Locale

/** m:ss, or h:mm:ss from one hour. */
fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

@Composable
fun songCountText(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.songs_count, count, count)

@Composable
fun albumCountText(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.albums_count, count, count)
