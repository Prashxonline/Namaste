package com.noob.music.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlin.math.PI
import kotlin.math.sin
import com.noob.music.R
import com.noob.music.data.ArtworkSize
import com.noob.music.data.LyricsUi
import com.noob.music.data.Song
import com.noob.music.playback.PlaybackUi
import com.noob.music.playback.SleepMode
import com.noob.music.playback.SleepState
import com.noob.music.ui.MusicActions
import com.noob.music.ui.components.AppText
import com.noob.music.ui.components.LocalAppHaptics
import com.noob.music.ui.components.SettingsRow
import com.noob.music.ui.components.ToggleRow
import com.noob.music.ui.components.formatTime
import com.noob.music.ui.components.ArtworkImage
import com.noob.music.ui.components.flightPlayer
import com.noob.music.ui.components.IconAction
import com.noob.music.ui.components.ToggleIconAction
import com.noob.music.ui.components.clickableScale
import com.noob.music.ui.components.focusRing
import com.noob.music.ui.components.rememberArtworkTint
import com.noob.music.ui.components.rememberPlaybackPosition
import com.noob.music.data.DownloadStatus
import com.noob.music.ui.components.LocalDownloads
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens
import androidx.compose.material3.CircularProgressIndicator


/**
 * S-06. Full-screen player. Background gradient follows the artwork colour; artwork breathes with
 * play / pause; swipe the artwork sideways for previous / next, swipe down anywhere to close.
 */
@Composable
fun NowPlayingScreen(
    playback: PlaybackUi,
    song: Song?,
    previousSong: Song?,
    nextSong: Song?,
    sleep: SleepState,
    liked: Boolean,
    keepScreenOn: Boolean,
    ambience: Boolean,
    lyrics: LyricsUi,
    lyricsOnline: Boolean,
    lyricStrip: Boolean,
    skipSilence: Boolean,
    songsById: Map<Long, Song>,
    likedIds: Set<Long>,
    queueOrigins: Map<String, com.noob.music.data.QueueOrigin>,
    subscribed: Boolean,
    onOpenSleep: () -> Unit,
    actions: MusicActions,
    /** Finger movement while swiping down (px, positive = down); the root turns it into sheet progress. */
    onDragSheet: (Float) -> Unit,
    /** Finger lifted: the root decides between closing and returning to open. */
    onReleaseSheet: () -> Unit,
    /** Pointer cancelled: the root returns the sheet to open. */
    onCancelSheet: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val hostView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }
    val motion = AppTheme.motion

    val tint = rememberArtworkTint(song?.artworkUri)
    val playerAccent by animateColorAsState(
        targetValue = colors.accent,
        animationSpec = tween(motion.short, easing = motion.easing),
        label = "playerAccent",
    )
    val washColor by animateColorAsState(
        targetValue = (tint ?: colors.accent).copy(alpha = if (colors.isDark) 0.24f else 0.11f),
        animationSpec = tween(motion.ambient, easing = motion.easing),
        label = "playerWash",
    )

    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var stage by remember { mutableStateOf(PlayerStage.Artwork) }
    val coverFlight = com.noob.music.ui.components.LocalArtworkFlight.current
    androidx.compose.runtime.SideEffect { coverFlight?.coverVisible = stage == PlayerStage.Artwork }
    androidx.compose.runtime.DisposableEffect(coverFlight) { onDispose { coverFlight?.coverVisible = true } }

    val latestDrag by androidx.compose.runtime.rememberUpdatedState(onDragSheet)
    val latestRelease by androidx.compose.runtime.rememberUpdatedState(onReleaseSheet)
    val latestCancel by androidx.compose.runtime.rememberUpdatedState(onCancelSheet)

    val lowRam = remember(context) {
        val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        am?.isLowRamDevice == true
    }
    val artSize = if (lowRam) ArtworkSize.Large else ArtworkSize.Player
    val artShape = RoundedCornerShape(AppTheme.corners.large)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .drawBehind {
                if (ambience) {
                    drawRect(
                        Brush.verticalGradient(
                            0.00f to washColor,
                            0.48f to Color.Transparent,
                        ),
                    )
                }
            }
            .pointerInput(sheet == null && stage == PlayerStage.Artwork) {
                if (sheet != null || stage != PlayerStage.Artwork) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = { latestRelease() },
                    onDragCancel = { latestCancel() },
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        latestDrag(delta)
                    },
                )
            },
    ) {
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        val wide = boxWidth > boxHeight

        // Horizontal swipe anywhere on the artwork stage skips previous / next track.
        val swipeScope = rememberCoroutineScope()
        val dragAccum = remember { floatArrayOf(0f) }
        val swipeThresholdPx = with(LocalDensity.current) { 96.dp.toPx() }
        val artSwipeModifier = if (stage == PlayerStage.Artwork) {
            Modifier.pointerInput(playback.hasNext, playback.hasPrevious) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum[0] = 0f },
                    onDragEnd = {
                        val d = dragAccum[0]
                        dragAccum[0] = 0f
                        swipeScope.launch {
                            when {
                                d < -swipeThresholdPx && playback.hasNext -> actions.next()
                                d > swipeThresholdPx && playback.hasPrevious -> actions.previous()
                            }
                        }
                    },
                    onDragCancel = { dragAccum[0] = 0f },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        dragAccum[0] += delta
                    },
                )
            }
        } else {
            Modifier
        }

        val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
            Box(stageMod.then(artSwipeModifier), contentAlignment = Alignment.Center) {
                when {
                    stage == PlayerStage.Lyrics && song != null ->
                        LyricsPanel(song, playback, lyrics, lyricsOnline, actions, Modifier.fillMaxSize().padding(vertical = Dimens.sm))
                    stage == PlayerStage.Queue ->
                        QueuePanel(playback, songsById, likedIds, queueOrigins, actions, Modifier.fillMaxSize().padding(vertical = Dimens.sm))
                    else -> {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (wide) 0.dp else 4.dp, vertical = Dimens.sm)
                                .aspectRatio(1f)
                                .clip(artShape)
                                .background(colors.surfaceRaised)
                                .border(Dimens.hairline, colors.divider, artShape),
                        ) {
                            if (song != null) {
                                ArtworkImage(
                                    uri = song.artworkUri,
                                    sizePx = artSize,
                                    shape = RectangleShape,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .flightPlayer(coverFlight),
                                    seed = song.album,
                                )
                            }
                        }
                    }
                }
            }
        }

        val controls: @Composable () -> Unit = {
            PlayerTrackInfo(playback, song, liked, playerAccent, actions)
            com.noob.music.ui.components.LyricStrip(
                song,
                playback,
                lyrics,
                lyricStrip && stage != PlayerStage.Lyrics,
                lyricsOnline,
                actions,
                onClick = { stage = PlayerStage.Lyrics },
            )
            Spacer(Modifier.height(10.dp))
            PlayerSeekSection(playback, song, playerAccent, actions)
            Spacer(Modifier.height(10.dp))
            PlayerTransportRow(playback, playerAccent, actions)
            Spacer(Modifier.height(16.dp))
            PlayerBottomDock(
                sleep = sleep,
                stage = stage,
                accent = playerAccent,
                onQueue = { stage = if (stage == PlayerStage.Queue) PlayerStage.Artwork else PlayerStage.Queue },
                onOutput = { openOutputPicker(context) },
                onSleep = onOpenSleep,
                onLyrics = { stage = if (stage == PlayerStage.Lyrics) PlayerStage.Artwork else PlayerStage.Lyrics },
            )
            Spacer(Modifier.height(Dimens.sm))
        }

        if (wide) {
            Row(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = Dimens.xl),
                horizontalArrangement = Arrangement.spacedBy(Dimens.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stageContent(Modifier.weight(1f).fillMaxSize())
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    PlayerHeader(song = song, actions = actions, onMore = { sheet = PlayerSheet.More })
                    Spacer(Modifier.height(Dimens.lg))
                    Column { controls() }
                }
            }
        } else {
            val compact = boxHeight < 640.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = Dimens.screenEdge),
            ) {
                PlayerHeader(song = song, actions = actions, onMore = { sheet = PlayerSheet.More })
                stageContent(
                    Modifier
                        .fillMaxWidth()
                        .then(if (compact) Modifier.padding(vertical = Dimens.sm) else Modifier.weight(1f)),
                )
                controls()
            }
        }

        when (sheet) {
            PlayerSheet.More -> MoreSheet(playback, song, skipSilence, subscribed, actions, onClose = { sheet = null })
            null -> Unit
        }
    }
}

private enum class PlayerSheet { More }

private enum class PlayerStage { Artwork, Lyrics, Queue }

@Composable
private fun PlayerHeader(song: Song?, actions: MusicActions, onMore: () -> Unit) {
    val colors = AppTheme.colors
    val label = song?.album?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.now_playing_title)
    Row(
        Modifier.fillMaxWidth().padding(top = Dimens.xs, bottom = Dimens.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconAction(
            icon = R.drawable.ic_expand_more,
            description = stringResource(R.string.cd_close_player),
            onClick = actions::back,
            size = Dimens.touchTarget,
            iconSize = Dimens.iconControl,
            tint = colors.textPrimary,
            container = colors.surface,
            modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
        )
        AppText(
            text = label,
            style = AppTheme.type.bodyStrong,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconAction(
            icon = R.drawable.ic_more,
            description = stringResource(R.string.more_title),
            onClick = onMore,
            size = Dimens.touchTarget,
            iconSize = Dimens.iconControl,
            tint = colors.textPrimary,
            container = colors.surface,
            modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
        )
    }
}

/**
 * F-107 / F-148: the More controls dropdown. Every row does something real:
 * speed chips, the skip-silence switch, the current audio output plus the system's own
 * sound/output settings, song radio, song details and an honest offline status.
 */
@Composable
internal fun MoreSheet(
    playback: PlaybackUi,
    song: Song?,
    skipSilence: Boolean,
    subscribed: Boolean,
    actions: MusicActions,
    onClose: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val outputLabel = remember(context) { outputDeviceLabel(context) }
    // F-148: a dropdown next to the More button instead of a bottom sheet (the tap that opened it
    // recorded the button's bounds in MenuAnchor).
    val anchor = remember { com.noob.music.ui.components.MenuAnchor.fresh() }
    com.noob.music.ui.components.AnchoredMenu(anchor = anchor, onDismiss = onClose, width = 320.dp) {
        Column(
            Modifier.padding(bottom = Dimens.xs),
        ) {
            AppText(
                text = stringResource(R.string.more_title),
                style = AppTheme.type.title,
                modifier = Modifier
                    .padding(horizontal = Dimens.screenEdge, vertical = Dimens.sm)
                    .semantics { heading() },
            )
            SpeedPicker(playback.speed, actions)
            ToggleRow(
                title = stringResource(R.string.more_silence),
                subtitle = stringResource(R.string.settings_skip_silence_body),
                checked = skipSilence,
                onCheckedChange = { actions.setSkipSilence(it) },
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenEdge, vertical = Dimens.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    AppText(
                        stringResource(R.string.more_output),
                        AppTheme.type.bodyStrong,
                    )
                    if (outputLabel.isNotEmpty()) {
                        AppText(
                            outputLabel,
                            AppTheme.type.bodySmall,
                            color = AppTheme.colors.textSecondary,
                        )
                    }
                }
            }
            SettingsRow(
                title = stringResource(R.string.player_sound),
                onClick = {
                    onClose()
                    actions.openEqualizer()
                },
            )
            SettingsRow(
                title = stringResource(R.string.more_play_on),
                onClick = {
                    onClose()
                    openOutputPicker(context)
                },
            )
            SettingsRow(
                title = stringResource(R.string.more_output_settings),
                onClick = {
                    runCatching {
                        val target = android.content.Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)
                        context.startActivity(target.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
            if (song != null && song.channelUrl != null) {
                SettingsRow(
                    title = if (subscribed) {
                        stringResource(R.string.more_unsubscribe, song.artist)
                    } else {
                        stringResource(R.string.more_subscribe, song.artist)
                    },
                    chevron = false,
                    onClick = {
                        onClose()
                        actions.toggleSubscription(song)
                    },
                )
            }
            if (song != null) {
                SettingsRow(
                    title = stringResource(R.string.menu_song_radio),
                    onClick = {
                        onClose()
                        actions.openRadio(song)
                    },
                )
                val shareContext = androidx.compose.ui.platform.LocalContext.current
                SettingsRow(
                    title = stringResource(R.string.menu_share),
                    onClick = {
                        onClose()
                        com.noob.music.ui.components.shareSong(shareContext, song)
                    },
                )
                SettingsRow(
                    title = stringResource(R.string.menu_details),
                    onClick = {
                        onClose()
                        actions.openSongDetails(song)
                    },
                )
            }
            if (song != null && song.videoId != null) {
                val downloads = LocalDownloads.current
                val saved = downloads.isSaved(song.videoId)
                Column(Modifier.padding(horizontal = Dimens.screenEdge, vertical = Dimens.lg)) {
                    AppText(stringResource(R.string.more_saved_status), AppTheme.type.bodyStrong)
                    AppText(
                        if (saved) {
                            stringResource(R.string.more_saved_in_app, song.format.ifBlank { "audio" })
                        } else {
                            stringResource(R.string.more_offline_stream)
                        },
                        AppTheme.type.bodySmall,
                        color = AppTheme.colors.textSecondary,
                    )
                }
                if (saved) {
                    SettingsRow(
                        title = stringResource(R.string.menu_save_device),
                        subtitle = stringResource(R.string.menu_save_device_body),
                        onClick = {
                            onClose()
                            actions.saveToDevice(song)
                        },
                    )
                    SettingsRow(
                        title = stringResource(R.string.menu_delete_download),
                        onClick = {
                            onClose()
                            actions.deleteDownload(song)
                        },
                    )
                } else if (downloads.item(song.videoId) == null) {
                    SettingsRow(
                        title = stringResource(R.string.menu_download),
                        onClick = {
                            onClose()
                            actions.downloadSong(song)
                        },
                    )
                }
            }
        }
    }
}

/**
 * F-201: opens the system's own output switcher (Bluetooth, cast and speaker choices) as a panel over the app.
 * The panel action is not part of the public SDK and differs between phone makers, so when no activity answers
 * the general sound settings open instead.
 */
private fun openOutputPicker(context: android.content.Context) {
    val flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
    val panel = android.content.Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
        .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
        .addFlags(flags)
    val opened = runCatching {
        if (panel.resolveActivity(context.packageManager) != null) {
            context.startActivity(panel)
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (!opened) {
        runCatching {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_SOUND_SETTINGS).addFlags(flags))
        }
    }
}

/** The current audio output as a short human label; empty when it cannot be read. */
private fun outputDeviceLabel(context: android.content.Context): String {
    val manager = context.getSystemService(android.content.Context.AUDIO_SERVICE)
        as? android.media.AudioManager ?: return ""
    val preference = intArrayOf(
        android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
        android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
        android.media.AudioDeviceInfo.TYPE_USB_DEVICE,
        android.media.AudioDeviceInfo.TYPE_USB_ACCESSORY,
        android.media.AudioDeviceInfo.TYPE_HDMI,
        android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    )
    val best = runCatching {
        manager.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.type in preference }
            .minBy { preference.indexOf(it.type) }
    }.getOrNull() ?: return ""
    return context.getString(
        when (best.type) {
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            -> R.string.output_bluetooth
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
            -> R.string.output_wired
            android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
            android.media.AudioDeviceInfo.TYPE_USB_DEVICE,
            android.media.AudioDeviceInfo.TYPE_USB_ACCESSORY,
            -> R.string.output_usb
            android.media.AudioDeviceInfo.TYPE_HDMI -> R.string.output_hdmi
            else -> R.string.output_speaker
        },
    )
}


@Composable
private fun PlayerTrackInfo(
    playback: PlaybackUi,
    song: Song?,
    liked: Boolean,
    accent: Color,
    actions: MusicActions,
) {
    val colors = AppTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            com.noob.music.ui.components.MarqueeText(
                text = playback.title,
                style = AppTheme.type.headline,
                color = colors.textPrimary,
            )
            AppText(
                text = playback.artist,
                style = AppTheme.type.body,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (song != null && playback.artist.isNotBlank()) {
                    Modifier
                        .heightIn(min = Dimens.touchTarget)
                        .clickableScale(pressedScale = 0.97f) { actions.openArtistOf(song) }
                        .wrapContentHeight(Alignment.CenterVertically)
                } else {
                    Modifier
                },
            )
        }
        if (song != null) {
            DownloadButton(song, accent, actions)
            ToggleIconAction(
                icon = if (liked) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                description = stringResource(if (liked) R.string.cd_unlike else R.string.cd_like),
                active = liked,
                onClick = { actions.toggleLike(song.id) },
                inactiveTint = colors.textSecondary,
            )
        }
    }
}

/** The quick download control next to the heart: download, progress (tap cancels) or saved. */
@Composable
private fun DownloadButton(song: Song, accent: Color, actions: MusicActions) {
    val colors = AppTheme.colors
    val videoId = song.videoId ?: return
    val downloads = LocalDownloads.current
    val item = downloads.item(videoId)
    val cancelLabel = stringResource(R.string.menu_cancel_download)
    when {
        downloads.isSaved(videoId) -> IconAction(
            icon = R.drawable.ic_check,
            description = stringResource(R.string.cd_downloaded),
            onClick = {},
            tint = accent,
        )
        item != null && item.status != DownloadStatus.Failed -> Box(
            Modifier
                .size(Dimens.touchTarget)
                .clickableScale { actions.cancelDownload(videoId) }
                .semantics { contentDescription = cancelLabel },
            contentAlignment = Alignment.Center,
        ) {
            val progress = item.progress
            if (progress >= 0f) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = accent,
                    trackColor = colors.divider,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = accent,
                    trackColor = colors.divider,
                )
            }
        }
        else -> IconAction(
            icon = R.drawable.ic_download,
            description = stringResource(R.string.cd_download, song.title),
            onClick = { actions.downloadSong(song) },
            tint = colors.textPrimary,
        )
    }
}

/**
 * Animated wavy seek bar styled in Namaste's theme colors.
 * Smoothly oscillates while playing; flattens to a straight line when paused or dragged.
 */
@Composable
private fun PlayerSeekSection(
    playback: PlaybackUi,
    song: Song?,
    accent: Color,
    actions: MusicActions,
) {
    val colors = AppTheme.colors
    val motion = AppTheme.motion
    val haptics = LocalAppHaptics.current
    val position = rememberPlaybackPosition(playback.mediaId, playback.isPlaying, actions::position)
    val duration = if (playback.durationMs > 0L) playback.durationMs else song?.durationMs ?: 0L

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    var widthPx by remember { mutableStateOf(1f) }
    var phase by remember { mutableStateOf(0f) }

    val waveAmp by animateFloatAsState(
        targetValue = if (playback.isPlaying && !dragging && !motion.reduce) 1f else 0f,
        animationSpec = tween(220),
        label = "waveAmp",
    )

    LaunchedEffect(playback.isPlaying, dragging, motion.reduce) {
        if (!playback.isPlaying || dragging || motion.reduce) return@LaunchedEffect
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phase += dt * 4.2f
                }
                last = now
            }
        }
    }

    val safeDuration = duration.coerceAtLeast(1L)
    val displayPosMs = if (dragging) {
        (dragFraction * safeDuration).toLong()
    } else {
        position.longValue.coerceIn(0L, safeDuration)
    }
    val fraction = if (duration > 0L) {
        (displayPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val thumbR = with(density) { 6.5.dp.toPx() }
        val strokePx = with(density) { 3.5.dp.toPx() }
        val maxAmpPx = with(density) { 4.2.dp.toPx() }
        val waveLenPx = with(density) { 30.dp.toPx() }
        val wavePath = remember { Path() }

        val seekLabel = stringResource(R.string.seek_label)
        val seekState = if (duration > 0L) {
            stringResource(R.string.seek_state, formatTime(displayPosMs), formatTime(duration))
        } else {
            ""
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dimens.touchTarget)
                .semantics {
                    contentDescription = seekLabel
                    if (seekState.isNotEmpty()) stateDescription = seekState
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = fraction.coerceIn(0f, 1f),
                        range = 0f..1f,
                    )
                    if (duration > 0L) {
                        setProgress { value ->
                            val target = (value.coerceIn(0f, 1f) * duration).toLong()
                            actions.seekTo(target)
                            position.longValue = target
                            true
                        }
                    }
                }
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(duration) {
                    if (duration <= 0L) return@pointerInput
                    detectTapGestures { offset ->
                        val f = (offset.x / widthPx).coerceIn(0f, 1f)
                        val target = (f * duration).toLong()
                        haptics.seekTick()
                        actions.seekTo(target)
                        position.longValue = target
                    }
                }
                .pointerInput(duration) {
                    if (duration <= 0L) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            haptics.seekTick()
                        },
                        onDragEnd = {
                            val target = (dragFraction * duration).toLong()
                            dragging = false
                            actions.seekTo(target)
                            position.longValue = target
                        },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                val cy = size.height / 2f
                val activeX = (size.width * fraction).coerceIn(0f, size.width)

                // Straight inactive track
                drawLine(
                    color = colors.controlOutline.copy(alpha = 0.35f),
                    start = Offset(activeX, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )

                // Wavy active track
                if (activeX > 1f) {
                    wavePath.reset()
                    val step = 4f
                    val amp = maxAmpPx * waveAmp
                    var x = 0f
                    while (x <= activeX) {
                        val edgeFade = ((activeX - x) / 22f).coerceIn(0f, 1f)
                        val y = cy + sin((x / waveLenPx) * (2f * PI.toFloat()) - phase) * amp * edgeFade
                        if (x == 0f) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                        x += step
                    }
                    wavePath.lineTo(activeX, cy)
                    drawPath(
                        path = wavePath,
                        color = accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Crisp circular thumb
                drawCircle(
                    color = accent,
                    radius = if (dragging) thumbR * 1.25f else thumbR,
                    center = Offset(activeX, cy),
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            AppText(formatTime(displayPosMs), AppTheme.type.caption, color = colors.textSecondary)
            val remaining = (duration - displayPosMs).coerceAtLeast(0L)
            AppText(if (duration > 0L) "-${formatTime(remaining)}" else "0:00", AppTheme.type.caption, color = colors.textSecondary)
        }
    }
}

@Composable
private fun PlayerTransportRow(playback: PlaybackUi, accent: Color, actions: MusicActions) {
    val colors = AppTheme.colors
    val repeatIcon = if (playback.repeatMode == Player.REPEAT_MODE_ONE) {
        R.drawable.ic_repeat_one
    } else {
        R.drawable.ic_repeat
    }
    val repeatDescription = stringResource(
        when (playback.repeatMode) {
            Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
            Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
            else -> R.string.cd_repeat_off
        },
    )
    val playPauseLabel = stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToggleIconAction(
            icon = R.drawable.ic_shuffle,
            description = stringResource(if (playback.shuffle) R.string.cd_shuffle_on else R.string.cd_shuffle_off),
            active = playback.shuffle,
            onClick = actions::toggleShuffle,
            inactiveTint = colors.textSecondary,
        )
        IconAction(
            icon = R.drawable.ic_skip_previous,
            description = stringResource(R.string.cd_previous),
            onClick = actions::previous,
            size = Dimens.touchTarget,
            iconSize = Dimens.iconTransport,
            tint = colors.textPrimary,
        )
        Box(
            Modifier
                .size(72.dp)
                .focusRing(CircleShape)
                .clickableScale(pressedScale = 0.94f, onClick = actions::togglePlayPause)
                .clip(CircleShape)
                .background(accent)
                .semantics { contentDescription = playPauseLabel },
            contentAlignment = Alignment.Center,
        ) {
            if (playback.isBuffering) {
                CircularProgressIndicator(
                    color = colors.onAccent,
                    trackColor = Color.Transparent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Crossfade(
                    targetState = playback.isPlaying,
                    animationSpec = tween(AppTheme.motion.short, easing = AppTheme.motion.easing),
                    label = "playerPlayPause",
                ) { isPlaying ->
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
        IconAction(
            icon = R.drawable.ic_skip_next,
            description = stringResource(R.string.cd_next),
            onClick = actions::next,
            enabled = playback.hasNext,
            size = Dimens.touchTarget,
            iconSize = Dimens.iconTransport,
            tint = colors.textPrimary,
        )
        ToggleIconAction(
            icon = repeatIcon,
            description = repeatDescription,
            active = playback.repeatMode != Player.REPEAT_MODE_OFF,
            onClick = actions::cycleRepeat,
            inactiveTint = colors.textSecondary,
        )
    }
}

/**
 * Solid theme-matched bottom dock matching SolidBottomNav & MiniPlayer:
 * [ Queue ]  ( Output )  ( Sleep )  [ Lyrics ]
 */
@Composable
private fun PlayerBottomDock(
    sleep: SleepState,
    stage: PlayerStage,
    accent: Color,
    onQueue: () -> Unit,
    onOutput: () -> Unit,
    onSleep: () -> Unit,
    onLyrics: () -> Unit,
) {
    val sleepActive = sleep.mode != SleepMode.Off
    val sleepDesc = when (sleep.mode) {
        SleepMode.Timer -> formatTime(sleep.remainingMs)
        SleepMode.EndOfTrack -> stringResource(R.string.sleep_end_short)
        SleepMode.Off -> stringResource(R.string.player_sleep)
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockWidePill(
            icon = R.drawable.ic_queue,
            label = stringResource(R.string.player_queue),
            active = stage == PlayerStage.Queue,
            accent = accent,
            onClick = onQueue,
            modifier = Modifier.weight(1f),
        )
        DockCircleButton(
            icon = R.drawable.ic_headphones,
            description = stringResource(R.string.more_play_on),
            active = false,
            accent = accent,
            onClick = onOutput,
        )
        DockCircleButton(
            icon = R.drawable.ic_timer,
            description = sleepDesc,
            active = sleepActive,
            accent = accent,
            onClick = onSleep,
        )
        DockWidePill(
            icon = R.drawable.ic_lyrics,
            label = stringResource(R.string.player_lyrics),
            active = stage == PlayerStage.Lyrics,
            accent = accent,
            onClick = onLyrics,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DockWidePill(
    @androidx.annotation.DrawableRes icon: Int,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val bg = if (active) colors.surfaceHigh else colors.surface
    val fg = if (active) accent else colors.textPrimary
    val border = if (active) accent.copy(alpha = 0.45f) else colors.divider
    Row(
        modifier
            .height(Dimens.touchTarget)
            .focusRing(CircleShape)
            .clip(CircleShape)
            .background(bg)
            .border(Dimens.hairline, border, CircleShape)
            .clickableScale(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        AppText(label, AppTheme.type.label, color = fg, maxLines = 1)
    }
}

@Composable
private fun DockCircleButton(
    @androidx.annotation.DrawableRes icon: Int,
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val bg = if (active) colors.surfaceHigh else colors.surface
    val fg = if (active) accent else colors.textPrimary
    val border = if (active) accent.copy(alpha = 0.45f) else colors.divider
    Box(
        Modifier
            .size(Dimens.touchTarget)
            .focusRing(CircleShape)
            .clip(CircleShape)
            .background(bg)
            .border(Dimens.hairline, border, CircleShape)
            .clickableScale(pressedScale = 0.95f, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
    }
}
