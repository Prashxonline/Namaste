package com.noob.music.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing, sizing and nested-radius tokens on a strict 4dp grid. */
object Dimens {
    // Spacing scale (base unit 4dp)
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    val screenEdge: Dp = 20.dp
    val touchTarget: Dp = 48.dp

    // Component sizes
    val artworkRow: Dp = 52.dp
    val artworkMini: Dp = 44.dp
    val artworkQuick: Dp = 56.dp
    val artworkCard: Dp = 148.dp
    val artworkHeader: Dp = 232.dp
    val artworkMax: Dp = 380.dp
    val avatarCard: Dp = 112.dp
    val playButton: Dp = 72.dp
    val playButtonSmall: Dp = 56.dp
    val miniPlay: Dp = 40.dp
    val gridMinCell: Dp = 156.dp
    val rowMinHeight: Dp = 68.dp
    val miniPlayerHeight: Dp = 64.dp
    val bottomNavHeight: Dp = 64.dp
    val listMaxWidth: Dp = 720.dp
    val topBarHeight: Dp = 56.dp
    val searchFieldHeight: Dp = 48.dp
    val chipHeight: Dp = 36.dp
    val seekTouchHeight: Dp = 40.dp
    val seekTrack: Dp = 4.dp
    val seekTrackActive: Dp = 8.dp

    // Icon sizes (consistent scale)
    val iconInline: Dp = 18.dp
    val iconControl: Dp = 22.dp
    val iconTransport: Dp = 32.dp
    val iconPrimary: Dp = 36.dp

    // Nested radius scale (inner = outer - padding)
    val radiusSmall: Dp = 8.dp
    val radiusMedium: Dp = 12.dp
    val radiusLarge: Dp = 16.dp
    val radiusXLarge: Dp = 22.dp

    val hairline: Dp = 1.dp
    val focusRingWidth: Dp = 2.dp
}
