package com.noob.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Semantic colour roles for NoobMusic — Warm Obsidian & Signal Amber studio deck palette.
 * Neutral warm-charcoal ramp with quiet hairlines and a high-contrast amber accent so album art
 * carries the color while playback controls stay unmistakable.
 */
@Immutable
data class AppColors(
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHigh: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val controlOutline: Color,
    val accent: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val error: Color,
    val focusRing: Color,
    val isDark: Boolean,
) {
    /** Solid brand fill kept for API compatibility (no hue-to-hue gradients in chrome). */
    val gradient: Brush get() = Brush.linearGradient(listOf(accent, accent))

    /** Solid horizontal brand fill (progress tracks). */
    val gradientHorizontal: Brush get() = Brush.horizontalGradient(listOf(accent, accent))
}

val DarkColors = AppColors(
    canvas = Color(0xFF0B0B0C),
    surface = Color(0xFF131315),
    surfaceRaised = Color(0xFF1B1B1E),
    surfaceHigh = Color(0xFF252529),
    textPrimary = Color(0xFFF2EFEA),
    textSecondary = Color(0xFFA39E96),
    divider = Color(0x17FFFFFF),
    controlOutline = Color(0xFF7D7870),
    accent = Color(0xFFF08A4B),
    accentStart = Color(0xFFF08A4B),
    accentEnd = Color(0xFFF08A4B),
    onAccent = Color(0xFF170C05),
    error = Color(0xFFF05252),
    focusRing = Color(0xFFF08A4B),
    isDark = true,
)

val LightColors = AppColors(
    canvas = Color(0xFFF7F4EF),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFEFEAE2),
    surfaceHigh = Color(0xFFE4DDD2),
    textPrimary = Color(0xFF171512),
    textSecondary = Color(0xFF5C564F),
    divider = Color(0x16171512),
    controlOutline = Color(0xFF78716A),
    accent = Color(0xFFA33D0E),
    accentStart = Color(0xFFA33D0E),
    accentEnd = Color(0xFFA33D0E),
    onAccent = Color(0xFFFFFFFF),
    error = Color(0xFFB32424),
    focusRing = Color(0xFFA33D0E),
    isDark = false,
)

val LocalAppColors = staticCompositionLocalOf { DarkColors }
