package com.noob.music.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noob.music.R
import com.noob.music.playback.SleepMode
import com.noob.music.playback.SleepState
import com.noob.music.ui.MusicActions
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

/**
 * Sleep timer as a liquid-glass dialog (look from the supplied Kyant0 dialog sample, fixed values -
 * not user-customisable). Drawn in the overlay layer so it blurs the player behind it. Without glass
 * it is a plain solid card.
 */
@Composable
fun SleepDialog(sleep: SleepState, actions: MusicActions, onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    val buttonFill = colors.surfaceHigh
    val contentColor = colors.textPrimary
    val accentColor = colors.accent
    val dimColor = if (colors.isDark) Color.Black.copy(0.6f) else Color(0xFF1A1A26).copy(0.32f)
    val shape = RoundedCornerShape(Dimens.radiusXLarge)

    BackHandler(onBack = onDismiss)

    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(dimColor)
            .clickable(interactionSource = noRipple, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(40.dp)
                .widthIn(max = 400.dp)
                .clip(shape)
                .background(colors.surfaceRaised)
                .border(1.dp, colors.divider, shape)
                .fillMaxWidth()
                // Taps inside the card must not reach the dismiss scrim.
                .clickable(interactionSource = noRipple, indication = null, onClick = {}),
        ) {
            BasicText(
                stringResource(R.string.sleep_title),
                Modifier
                    .padding(28.dp, 24.dp, 28.dp, 4.dp)
                    .semantics { heading() },
                style = TextStyle(contentColor, 24.sp, FontWeight.Medium),
            )
            val status = when (sleep.mode) {
                SleepMode.Timer -> stringResource(R.string.sleep_status_timer, formatTime(sleep.remainingMs))
                SleepMode.EndOfTrack -> stringResource(R.string.sleep_status_end)
                SleepMode.Off -> stringResource(R.string.sleep_status_off)
            }
            BasicText(
                status,
                Modifier.padding(28.dp, 0.dp, 28.dp, 8.dp),
                style = TextStyle(contentColor.copy(0.68f), 15.sp),
            )
            Column(
                Modifier.padding(24.dp, 4.dp, 24.dp, 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    GlassDialogButton(
                        text = stringResource(R.string.sleep_minutes, minutes),
                        background = buttonFill,
                        textColor = contentColor,
                        onClick = {
                            actions.startSleepTimer(minutes)
                            onDismiss()
                        },
                    )
                }
                GlassDialogButton(
                    text = stringResource(R.string.sleep_end_of_song),
                    background = buttonFill,
                    textColor = contentColor,
                    onClick = {
                        actions.sleepAtEndOfTrack()
                        onDismiss()
                    },
                )
            }
            Row(
                Modifier
                    .padding(24.dp, 12.dp, 24.dp, 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassDialogButton(
                    text = stringResource(R.string.sel_cancel),
                    background = buttonFill,
                    textColor = contentColor,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                if (sleep.mode != SleepMode.Off) {
                    GlassDialogButton(
                        text = stringResource(R.string.sleep_turn_off),
                        background = accentColor,
                        textColor = colors.onAccent,
                        onClick = {
                            actions.cancelSleep()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassDialogButton(
    text: String,
    background: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMedium))
            .background(background)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, style = TextStyle(textColor, 16.sp))
    }
}
