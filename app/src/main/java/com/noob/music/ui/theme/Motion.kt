package com.noob.music.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Motion durations in ms and one shared ease-out curve. When the system animation scale is 0
 * ("reduce motion"), every duration is 0 and decorative loops are switched off ([reduce]).
 */
@Immutable
class MotionSpec(val reduce: Boolean) {
    val short: Int = if (reduce) 0 else 140
    val medium: Int = if (reduce) 0 else 220
    val long: Int = if (reduce) 0 else 360
    /** Colour changes that follow the artwork (Now Playing, headers). */
    val ambient: Int = if (reduce) 0 else 500
    val easing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

val LocalMotion = staticCompositionLocalOf { MotionSpec(reduce = false) }
