package com.noob.music.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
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
import com.noob.music.ui.MusicActions
import com.noob.music.ui.components.AppText
import com.noob.music.ui.components.LocalAppHaptics
import com.noob.music.ui.components.ToggleRow
import com.noob.music.ui.components.clickableScale
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

private data class OpenSourceRepo(val name: String, val note: String, val url: String)

/** Projects NoobMusic is built on or uses; every address is the project's public repository. */
private val OpenSourceRepos = listOf(
    OpenSourceRepo("NewPipe Extractor", "TeamNewPipe · GPL-3.0", "https://github.com/TeamNewPipe/NewPipeExtractor"),
    OpenSourceRepo("Lucide icons", "Lucide · ISC", "https://github.com/lucide-icons/lucide"),
    OpenSourceRepo("Plus Jakarta Sans", "Tokotype · OFL-1.1", "https://github.com/tokotype/PlusJakartaSans"),
    OpenSourceRepo("LRCLIB (synced lyrics)", "tranxuanthang", "https://github.com/tranxuanthang/lrclib"),
    OpenSourceRepo("AndroidX Media3", "Google · Apache-2.0", "https://github.com/androidx/media"),
    OpenSourceRepo("Jetpack Compose and AndroidX", "Google · Apache-2.0", "https://github.com/androidx/androidx"),
    OpenSourceRepo("Kotlin", "JetBrains · Apache-2.0", "https://github.com/JetBrains/kotlin"),
    OpenSourceRepo("Kotlin coroutines", "JetBrains · Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
)

internal fun openUrl(context: android.content.Context, url: String, noBrowser: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show()
    }
}

/**
 * About NoobMusic: app icon, name, tagline, version pill, a single creator Telegram profile card,
 * grouped app info actions, and open-source attributions. Lightweight flat surfaces for low-end devices.
 */
@Composable
fun AboutPage(actions: MusicActions, onOpenPrivacy: () -> Unit) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }
    val noBrowser = stringResource(R.string.about_no_browser)
    val profileUrl = stringResource(R.string.about_profile_url).trim()
    val profileHandle = stringResource(R.string.about_profile_handle)
    val profileSubtitle = stringResource(R.string.about_profile_subtitle)
    val profileLabel = stringResource(R.string.about_profile)
    val logoLabel = stringResource(R.string.about_logo_cd)
    val cardShape = RoundedCornerShape(Dimens.radiusLarge)

    var showLicences by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val updateState by AppUpdater.state.collectAsStateWithLifecycle()
    val haptics = LocalAppHaptics.current
    androidx.compose.runtime.LaunchedEffect(Unit) { AppUpdater.init(context) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenEdge, vertical = Dimens.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Brand hero header
        Box(
            Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(Dimens.radiusXLarge))
                .border(Dimens.hairline, colors.divider, RoundedCornerShape(Dimens.radiusXLarge))
                .semantics { contentDescription = logoLabel },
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
        Spacer(Modifier.height(Dimens.lg))
        AppText(
            text = stringResource(R.string.app_name),
            style = AppTheme.type.display,
            maxLines = 1,
            modifier = Modifier.semantics { heading() },
        )
        AppText(
            text = stringResource(R.string.about_tagline),
            style = AppTheme.type.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Dimens.xs),
        )
        if (version.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.md))
            Box(
                Modifier
                    .clip(RoundedCornerShape(Dimens.radiusSmall))
                    .background(colors.surfaceRaised)
                    .border(Dimens.hairline, colors.divider, RoundedCornerShape(Dimens.radiusSmall))
                    .padding(horizontal = Dimens.sm, vertical = Dimens.xs),
            ) {
                AppText(
                    text = stringResource(R.string.about_version, version),
                    style = AppTheme.type.numeric,
                    color = colors.textSecondary,
                )
            }
        }

        // Single creator profile card (Telegram)
        if (profileUrl.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.xl))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surface)
                    .border(Dimens.hairline, colors.divider, cardShape)
                    .clickableScale(pressedScale = 0.985f) { openUrl(context, profileUrl, noBrowser) }
                    .padding(Dimens.lg)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$profileLabel, $profileHandle"
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.profile_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(Dimens.hairline, colors.divider, CircleShape),
                )
                Spacer(Modifier.width(Dimens.md))
                Column(Modifier.weight(1f)) {
                    AppText(
                        text = profileHandle,
                        style = AppTheme.type.bodyStrong,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_telegram),
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(Dimens.xs))
                        AppText(
                            text = profileSubtitle,
                            style = AppTheme.type.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
                Spacer(Modifier.width(Dimens.sm))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(Dimens.radiusMedium))
                        .background(colors.surfaceRaised),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(Dimens.iconInline),
                    )
                }
            }
        }

        // Grouped app actions
        Spacer(Modifier.height(Dimens.xl))
        val updateSubtitle = when (updateState.stage) {
            UpdateStage.Checking -> stringResource(R.string.update_checking)
            UpdateStage.UpToDate -> stringResource(R.string.update_up_to_date)
            UpdateStage.Available, UpdateStage.Downloading, UpdateStage.Verifying, UpdateStage.ReadyToInstall ->
                updateState.release?.let { stringResource(R.string.update_version_line, it.versionName) }
                    ?: stringResource(R.string.update_available_short)
            UpdateStage.Failed -> stringResource(updateState.errorRes ?: R.string.update_failed)
            UpdateStage.Idle -> stringResource(R.string.update_idle)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.surface)
                .border(Dimens.hairline, colors.divider, cardShape),
        ) {
            AboutRow(
                icon = R.drawable.ic_download,
                title = stringResource(R.string.update_check_now),
                subtitle = updateSubtitle,
                chevron = false,
            ) {
                haptics.tap()
                if (updateState.release != null && updateState.stage != UpdateStage.Checking) {
                    AppUpdater.showSheet()
                } else {
                    AppUpdater.check(context, manual = true)
                }
            }
            AboutDivider()
            Box(Modifier.padding(horizontal = Dimens.xs)) {
                ToggleRow(
                    title = stringResource(R.string.update_auto),
                    subtitle = stringResource(if (updateState.autoCheck) R.string.update_auto_on else R.string.update_auto_off),
                    checked = updateState.autoCheck,
                    onCheckedChange = { AppUpdater.setAutoCheck(context, it) },
                )
            }
            AboutDivider()
            AboutRow(R.drawable.ic_scale, stringResource(R.string.about_licences)) { showLicences = true }
            AboutDivider()
            AboutRow(R.drawable.ic_shield_check, stringResource(R.string.about_privacy), onClick = onOpenPrivacy)
            AboutDivider()
            AboutRow(R.drawable.ic_save, stringResource(R.string.settings_restore), destructive = true, chevron = false) {
                confirmRestore = true
            }
        }

        // Open-source projects
        Spacer(Modifier.height(Dimens.xl))
        AppText(
            text = stringResource(R.string.about_open_source),
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.xs, vertical = Dimens.xs),
        )
        Spacer(Modifier.height(Dimens.xs))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.surface)
                .border(Dimens.hairline, colors.divider, cardShape),
        ) {
            OpenSourceRepos.forEachIndexed { index, repo ->
                if (index > 0) AboutDivider()
                AboutRow(R.drawable.ic_code, repo.name, subtitle = repo.note, chevron = false) {
                    openUrl(context, repo.url, noBrowser)
                }
            }
        }

        Spacer(Modifier.height(Dimens.xl))
        AppText(
            text = stringResource(R.string.about_made),
            style = AppTheme.type.caption,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }

    if (showLicences) {
        com.noob.music.ui.components.GlassDialog(
            title = stringResource(R.string.about_licences),
            body = stringResource(R.string.settings_licences),
            dismissLabel = stringResource(R.string.about_close),
            onDismiss = { showLicences = false },
        )
    }
    if (confirmRestore) {
        ConfirmDialog(
            title = stringResource(R.string.settings_restore),
            body = stringResource(R.string.settings_restore_body),
            confirmLabel = stringResource(R.string.settings_restore_confirm),
            onConfirm = {
                confirmRestore = false
                actions.resetSettings()
            },
            onDismiss = { confirmRestore = false },
        )
    }
}

@Composable
private fun AboutDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 68.dp),
        thickness = Dimens.hairline,
        color = AppTheme.colors.divider,
    )
}

@Composable
private fun AboutRow(
    icon: Int,
    title: String,
    destructive: Boolean = false,
    chevron: Boolean = true,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val ink = if (destructive) colors.error else colors.textPrimary
    val badgeBg = if (destructive) colors.error.copy(alpha = 0.14f) else colors.surfaceRaised
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickableScale(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = Dimens.lg, vertical = Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(Dimens.radiusSmall))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (destructive) colors.error else colors.textSecondary,
                modifier = Modifier.size(Dimens.iconInline),
            )
        }
        Spacer(Modifier.width(Dimens.md))
        Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
            AppText(title, AppTheme.type.bodyStrong, color = ink, maxLines = 2)
            if (subtitle != null) {
                AppText(subtitle, AppTheme.type.caption, color = colors.textSecondary, maxLines = 2)
            }
        }
        if (chevron) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.iconInline),
            )
        }
    }
}
