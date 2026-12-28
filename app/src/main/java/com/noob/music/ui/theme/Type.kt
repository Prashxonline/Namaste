package com.noob.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.noob.music.R

/** Plus Jakarta Sans (SIL Open Font License), bundled in res/font. */
val NoobMusicFont = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
)

/** Rozha One (SIL Open Font License) — high-contrast Devanagari display font for the "नमस्ते" wordmark. */
val HindiBrandFont = FontFamily(
    Font(R.font.rozha_one_regular, FontWeight.Normal),
)

/**
 * Type scale: hierarchy comes from size and neutral tone, weights stay restrained (400 / 500 / 600).
 * Tight tracking only on display text; zero or neutral on body and captions.
 */
@Immutable
data class AppType(
    /** Devanagari brand wordmark ("नमस्ते") on Home header. */
    val brandTitle: TextStyle = TextStyle(
        fontFamily = HindiBrandFont,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
    ),
    /** Screen titles on Home / Library / Search / About. */
    val display: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.4).sp,
    ),
    /** Track title on Now Playing, collection titles. */
    val headline: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    /** Section headers. */
    val title: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    /** Row titles. */
    val bodyStrong: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    val label: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
    /** Bottom navigation labels, captions, meta. */
    val caption: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp,
    ),
    /** Tabular figures so changing digits never jitter. */
    val numeric: TextStyle = TextStyle(
        fontFamily = NoobMusicFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    ),
)

val LocalAppType = staticCompositionLocalOf { AppType() }
