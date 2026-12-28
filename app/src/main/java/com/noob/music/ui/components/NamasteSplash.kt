package com.noob.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noob.music.R
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.HindiBrandFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Editorial Wordmark splash overlay shown briefly on cold launch:
 * Rozha One "नमस्ते" + expanding 2.5dp amber rule, fading straight into Home.
 * Respects system reduce-motion (completes immediately).
 */
@Composable
fun NamasteSplashOverlay(onFinished: () -> Unit) {
    val colors = AppTheme.colors
    val reduce = AppTheme.motion.reduce
    val wordAlpha = remember { Animatable(if (reduce) 1f else 0f) }
    val wordShift = remember { Animatable(if (reduce) 0f else 18f) }
    val ruleScale = remember { Animatable(if (reduce) 1f else 0f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(reduce) {
        if (reduce) {
            delay(220)
            onFinished()
            return@LaunchedEffect
        }
        launch { wordAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { wordShift.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        delay(160)
        ruleScale.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        delay(240)
        overlayAlpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(colors.canvas),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.app_title_hindi),
                fontFamily = HindiBrandFont,
                fontSize = 54.sp,
                lineHeight = 64.sp,
                fontWeight = FontWeight.Normal,
                color = colors.textPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha.value
                    translationY = wordShift.value
                },
            )
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .width(64.dp)
                    .height(2.5.dp)
                    .graphicsLayer { scaleX = ruleScale.value }
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
        AppText(
            text = stringResource(R.string.app_name),
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer { alpha = ruleScale.value },
        )
    }
}
