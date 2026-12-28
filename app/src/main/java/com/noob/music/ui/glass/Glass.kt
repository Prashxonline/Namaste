package com.noob.music.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.noob.music.ui.theme.AppTheme

/**
 * Flat solid surface helper with quiet hairline border when floating.
 * No offscreen blur layers, no colored shadows — calm chrome and fast on low-end devices.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    fallback: Color = AppTheme.colors.surfaceRaised,
    @Suppress("UNUSED_PARAMETER") tint: Color = AppTheme.colors.surface,
    floating: Boolean = false,
    @Suppress("UNUSED_PARAMETER") blurDp: Float? = null,
    @Suppress("UNUSED_PARAMETER") tintAlpha: Float? = null,
    @Suppress("UNUSED_PARAMETER") lensScale: Float = 1f,
): Modifier {
    val base = this.clip(shape).background(fallback)
    return if (floating) {
        base.border(1.dp, AppTheme.colors.divider, shape)
    } else {
        base
    }
}

/**
 * Restrained canvas background: quiet graphite/paper base with an optional subtle artwork tint
 * from the top edge (low opacity so surfaces stay neutral and album art carries the color).
 */
@Composable
fun Modifier.ambientBackground(wash: Color?): Modifier {
    val colors = AppTheme.colors
    return this
        .background(colors.canvas)
        .then(
            if (wash != null) {
                Modifier.drawBehind {
                    val alpha = if (colors.isDark) 0.22f else 0.14f
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(wash.copy(alpha = alpha), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.48f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(wash.copy(alpha = alpha * 0.7f), Color.Transparent),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.height * 0.65f,
                        ),
                    )
                }
            } else {
                Modifier
            },
        )
}
