package com.noob.music.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noob.music.R
import com.noob.music.data.AppUpdater
import com.noob.music.data.UpdateStage
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens
import java.util.Locale

/**
 * #1 Bottom Update Sheet matching Namaste's Warm Obsidian / Warm Paper & Signal Amber language.
 * Displays live version badge, grouped hairline changelog card, amber capsule button that fills
 * with download progress, and quiet Later / Skip controls (hidden on forceUpdate).
 */
@Composable
fun UpdateBottomSheetHost() {
    val state by AppUpdater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = AppTheme.colors
    val motion = AppTheme.motion
    val release = state.release
    val isShown = state.visible && release != null
    val force = release?.forceUpdate == true

    if (isShown && !force) {
        BackHandler { AppUpdater.dismissLater() }
    } else if (isShown && force) {
        // Prevent dismissing a required update via back gesture.
        BackHandler { }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (isShown) 0.56f else 0f,
        animationSpec = tween(if (motion.reduce) 0 else motion.short),
        label = "updateScrim",
    )

    if (scrimAlpha > 0.01f) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !force,
                    onClick = { AppUpdater.dismissLater() },
                ),
        )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = isShown,
            enter = if (motion.reduce) fadeIn() else slideInVertically(tween(motion.medium)) { it } + fadeIn(tween(motion.short)),
            exit = if (motion.reduce) fadeOut() else slideOutVertically(tween(motion.short)) { it } + fadeOut(tween(motion.short)),
        ) {
            if (release != null) {
                val sheetShape = RoundedCornerShape(
                    topStart = AppTheme.corners.large + 8.dp,
                    topEnd = AppTheme.corners.large + 8.dp,
                    bottomStart = AppTheme.corners.large + 4.dp,
                    bottomEnd = AppTheme.corners.large + 4.dp,
                )
                val notesShape = RoundedCornerShape(AppTheme.corners.large)
                val readyColor = if (colors.canvas.luminance() > 0.5f) Color(0xFF22735B) else Color(0xFF58C2A2)
                val primaryBg = if (state.stage == UpdateStage.ReadyToInstall) readyColor else colors.accent
                val onPrimary = if (primaryBg.luminance() > 0.45f) Color(0xFF120B06) else Color(0xFFFFFBF7)
                val sizeLabel = if (release.sizeBytes > 0L) {
                    String.format(Locale.ROOT, " · %.1f MB", release.sizeBytes / (1024f * 1024f))
                } else ""
                val badgeText = "v${state.installedVersion} → v${release.versionName}$sizeLabel"

                val prog by animateFloatAsState(
                    targetValue = when (state.stage) {
                        UpdateStage.Downloading -> (state.progressPercent / 100f).coerceIn(0f, 1f)
                        UpdateStage.Verifying, UpdateStage.ReadyToInstall -> 1f
                        else -> 0f
                    },
                    animationSpec = tween(if (motion.reduce) 0 else 120),
                    label = "updateProg",
                )

                val primaryLabel = when (state.stage) {
                    UpdateStage.Downloading -> if (state.progressPercent > 0) {
                        stringResource(R.string.update_downloading_percent, state.progressPercent)
                    } else {
                        stringResource(R.string.update_downloading)
                    }
                    UpdateStage.Verifying -> stringResource(R.string.update_verifying)
                    UpdateStage.ReadyToInstall -> stringResource(R.string.update_install)
                    UpdateStage.Failed -> stringResource(R.string.update_retry)
                    else -> stringResource(R.string.update_dialog_update)
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(sheetShape)
                        .background(colors.surface)
                        .border(Dimens.hairline, colors.divider, sheetShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { },
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Drag handle
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(34.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.divider),
                    )

                    // Header row: version pill + title + circular amber badge
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent.copy(alpha = 0.14f))
                                    .border(Dimens.hairline, colors.accent.copy(alpha = 0.30f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                                AppText(
                                    text = badgeText,
                                    style = AppTheme.type.caption,
                                    color = colors.accent,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            AppText(
                                text = stringResource(
                                    if (force) R.string.update_required_title else R.string.update_dialog_title,
                                ),
                                style = AppTheme.type.title,
                                color = colors.textPrimary,
                                modifier = Modifier.semantics { heading() },
                            )
                            AppText(
                                text = stringResource(R.string.update_checked_via),
                                style = AppTheme.type.caption,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.stage == UpdateStage.ReadyToInstall) {
                                        readyColor.copy(alpha = 0.16f)
                                    } else {
                                        colors.accent.copy(alpha = 0.14f)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (state.stage == UpdateStage.ReadyToInstall) R.drawable.ic_check else R.drawable.ic_download,
                                ),
                                contentDescription = null,
                                tint = if (state.stage == UpdateStage.ReadyToInstall) readyColor else colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // Grouped hairline changelog card
                    val notes = if (release.changelogLines.isNotEmpty()) {
                        release.changelogLines
                    } else {
                        listOf(stringResource(R.string.update_no_notes))
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(notesShape)
                            .background(colors.surfaceRaised)
                            .border(Dimens.hairline, colors.divider, notesShape),
                    ) {
                        notes.forEachIndexed { index, line ->
                            if (index > 0) {
                                HorizontalDivider(thickness = Dimens.hairline, color = colors.divider)
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                AppText("•", AppTheme.type.bodyStrong, color = colors.accent)
                                AppText(
                                    text = line,
                                    style = AppTheme.type.bodySmall,
                                    color = colors.textPrimary,
                                    maxLines = 3,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Force note / permission note / error
                    if (force && state.errorRes == null) {
                        AppText(
                            text = stringResource(R.string.update_required_note),
                            style = AppTheme.type.caption,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.needsInstallPermission && state.stage == UpdateStage.ReadyToInstall) {
                        AppText(
                            text = stringResource(R.string.update_allow_installs),
                            style = AppTheme.type.caption,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    state.errorRes?.let { errRes ->
                        AppText(
                            text = stringResource(errRes),
                            style = AppTheme.type.caption,
                            color = colors.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Primary amber capsule button that fills live with download progress
                    val downloadingCd = stringResource(R.string.update_downloading_cd, state.progressPercent)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(primaryBg)
                            .clickableScale(
                                enabled = state.stage != UpdateStage.Downloading && state.stage != UpdateStage.Verifying,
                                pressedScale = 0.98f,
                            ) {
                                when (state.stage) {
                                    UpdateStage.ReadyToInstall -> AppUpdater.installUpdate(context)
                                    UpdateStage.Available, UpdateStage.Failed -> AppUpdater.startDownload(context)
                                    else -> Unit
                                }
                            }
                            .semantics {
                                if (state.stage == UpdateStage.Downloading) contentDescription = downloadingCd
                            },
                    ) {
                        if (state.stage == UpdateStage.Downloading || state.stage == UpdateStage.Verifying) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(prog)
                                    .background(Color.White.copy(alpha = 0.22f)),
                            )
                        }
                        AppText(
                            text = primaryLabel,
                            style = AppTheme.type.bodyStrong,
                            color = onPrimary,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    // Secondary actions row
                    if (state.stage == UpdateStage.Downloading) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SheetOutlineButton(
                                text = stringResource(R.string.update_cancel),
                                modifier = Modifier.weight(1f),
                            ) {
                                AppUpdater.cancelDownload()
                            }
                        }
                    } else if (!force) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SheetOutlineButton(
                                text = stringResource(R.string.update_later),
                                modifier = Modifier.weight(1f),
                            ) {
                                AppUpdater.dismissLater()
                            }
                            SheetOutlineButton(
                                text = if (state.stage == UpdateStage.Failed) {
                                    stringResource(R.string.update_open_page)
                                } else {
                                    stringResource(R.string.update_skip_label, release.versionName)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                if (state.stage == UpdateStage.Failed) {
                                    AppUpdater.openReleasePage(context)
                                } else {
                                    AppUpdater.skipCurrentVersion(context)
                                }
                            }
                        }
                    } else if (state.stage == UpdateStage.Failed) {
                        SheetOutlineButton(
                            text = stringResource(R.string.update_open_page),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppUpdater.openReleasePage(context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetOutlineButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Box(
        modifier
            .height(Dimens.touchTarget)
            .focusRing(CircleShape)
            .clip(CircleShape)
            .border(Dimens.hairline, colors.controlOutline.copy(alpha = 0.55f), CircleShape)
            .clickableScale(pressedScale = 0.97f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}
