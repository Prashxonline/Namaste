package com.noob.music.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.noob.music.ui.theme.AppTheme

/**
 * Display-only switch (the row around it owns the click and Role.Switch semantics).
 */
@Composable
fun GlassSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val duration = AppTheme.motion.short
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.surfaceHigh,
        animationSpec = tween(duration),
        label = "switchTrack",
    )
    val thumbX by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(duration),
        label = "switchThumb",
    )
    Box(
        modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, if (checked) Color.Transparent else colors.controlOutline.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .size(28.dp)
                .background(if (checked) colors.onAccent else colors.textSecondary, CircleShape),
        )
    }
}
