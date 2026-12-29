package com.noob.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noob.music.R
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens
import com.noob.music.ui.theme.HindiBrandFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Signature Namaste cold-launch splash screen:
 * - Soft ambient radial bloom matched to the active theme
 * - Circular hibiscus emblem framed by a sweeping Signal Amber arc
 * - 4 subtle pulsing equalizer bars
 * - Kalam Bold "नमस्ते" wordmark with a left-to-right brush underline
 * - Smooth lift-and-fade exit (~1.1 s); respects system reduce-motion.
 */
@Composable
fun NamasteSplashOverlay(onFinished: () -> Unit) {
    val colors = AppTheme.colors
    val reduce = AppTheme.motion.reduce

    val logoScale = remember { Animatable(if (reduce) 1f else 0.72f) }
    val logoAlpha = remember { Animatable(if (reduce) 1f else 0f) }
    val ringSweep = remember { Animatable(if (reduce) 360f else 0f) }
    val barsAlpha = remember { Animatable(if (reduce) 1f else 0f) }
    val wordAlpha = remember { Animatable(if (reduce) 1f else 0f) }
    val wordShift = remember { Animatable(if (reduce) 0f else 22f) }
    val wordScale = remember { Animatable(if (reduce) 1f else 0.94f) }
    val ruleScale = remember { Animatable(if (reduce) 1f else 0f) }
    val footAlpha = remember { Animatable(if (reduce) 1f else 0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    var wavePhase by remember { mutableStateOf(0f) }

    LaunchedEffect(reduce) {
        if (reduce) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    wavePhase += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f) * 8.0f
                }
                last = now
            }
        }
    }

    LaunchedEffect(reduce) {
        if (reduce) {
            delay(260)
            onFinished()
            return@LaunchedEffect
        }
        launch { logoAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            )
        }
        launch { ringSweep.animateTo(360f, tween(760, easing = FastOutSlowInEasing)) }

        delay(120)
        launch { barsAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch { wordAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { wordShift.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        launch { wordScale.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }

        delay(220)
        launch { ruleScale.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) }
        launch { footAlpha.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }

        delay(480)
        launch { exitScale.animateTo(1.035f, tween(240, easing = FastOutSlowInEasing)) }
        exitAlpha.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        onFinished()
    }

    val glowAlpha = if (colors.isDark) 0.22f else 0.12f
    val accentColor = colors.accent

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(colors.canvas)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.45f),
                        radius = size.minDimension * 0.85f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Circular hibiscus emblem + live sweeping amber ring
            Box(
                Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val strokePx = 2.8.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = colors.divider.copy(alpha = 0.65f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx),
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = ringSweep.value,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
                Box(
                    Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .border(Dimens.hairline, colors.divider, CircleShape),
                ) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().scale(1.5f),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 4 subtle pulsing amber audio bars
            Row(
                Modifier
                    .height(20.dp)
                    .graphicsLayer { alpha = barsAlpha.value },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val baseHeights = floatArrayOf(0.55f, 1.0f, 0.72f, 0.90f)
                for (i in baseHeights.indices) {
                    val pulse = if (reduce) {
                        baseHeights[i]
                    } else {
                        (0.40f + 0.60f * ((sin(wavePhase + i * 0.95f) + 1f) * 0.5f)) * baseHeights[i]
                    }
                    Box(
                        Modifier
                            .width(3.5.dp)
                            .height((18f * pulse.coerceIn(0.32f, 1f)).dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Expressive Kalam Bold "नमस्ते" wordmark
            Text(
                text = stringResource(R.string.app_title_hindi),
                fontFamily = HindiBrandFont,
                fontSize = 60.sp,
                lineHeight = 74.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha.value
                    translationY = wordShift.value
                    scaleX = wordScale.value
                    scaleY = wordScale.value
                },
            )

            // Left-to-right amber brush underline
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .width(92.dp)
                    .height(3.dp)
                    .graphicsLayer {
                        scaleX = ruleScale.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }

        // Subtle footer pill
        AppText(
            text = "${stringResource(R.string.app_name).lowercase()} · offline first",
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
                .graphicsLayer { alpha = footAlpha.value },
        )
    }
}
