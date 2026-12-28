package com.noob.music.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.noob.music.R
import com.noob.music.data.ArtworkSize
import com.noob.music.data.LyricsUi
import com.noob.music.data.Song
import com.noob.music.playback.PlaybackUi
import com.noob.music.playback.SleepMode
import com.noob.music.playback.SleepState
import com.noob.music.ui.MusicActions
import com.noob.music.ui.components.AppText
import com.noob.music.ui.components.SettingsRow
import com.noob.music.ui.components.ToggleRow
import com.noob.music.ui.components.formatTime
import com.noob.music.ui.components.ArtworkImage
import com.noob.music.ui.components.flightPlayer
import com.noob.music.ui.components.IconAction
import com.noob.music.ui.components.SeekBar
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
    val hostView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }
    val motion = AppTheme.motion

    val tint = rememberArtworkTint(song?.artworkUri)
    val top by animateColorAsState(
        targetValue = tint?.let { lerp(colors.canvas, it, if (colors.isDark) 0.34f else 0.22f) }
            ?: lerp(colors.canvas, colors.surfaceHigh, 0.35f),
        animationSpec = tween(motion.ambient, easing = motion.easing),
        label = "playerTint",
    )

    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    // Lyrics / queue replace the artwork while active; tapping the same button again brings it back.
    var stage by remember { mutableStateOf(PlayerStage.Artwork) }
    // Lyrics / queue are showing: the cover must not fly over them when the player is dragged or closed (F-212).
    val coverFlight = com.noob.music.ui.components.LocalArtworkFlight.current
    androidx.compose.runtime.SideEffect { coverFlight?.coverVisible = stage == PlayerStage.Artwork }
    androidx.compose.runtime.DisposableEffect(coverFlight) { onDispose { coverFlight?.coverVisible = true } }

    // Swipe down to close: the finger drives the ROOT sheet (the same value Predictive Back and the cover flight
    // use), so the screen, the flying cover and the bars all follow one progress. Latest callbacks are read
    // through updated state because the pointer block below is keyed on the stage, not on them.
    val latestDrag by androidx.compose.runtime.rememberUpdatedState(onDragSheet)
    val latestRelease by androidx.compose.runtime.rememberUpdatedState(onReleaseSheet)
    val latestCancel by androidx.compose.runtime.rememberUpdatedState(onCancelSheet)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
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
        Box(
            Modifier
                .matchParentSize()
                .background(colors.canvas)
                .then(
                if (ambience) {
                    val strength = if (colors.isDark) 0.30f else 0.20f
                    Modifier.drawBehind {
                        drawRect(
                            Brush.verticalGradient(
                                colors = listOf(top.copy(alpha = strength), Color.Transparent),
                                startY = 0f,
                                endY = size.height * 0.46f,
                            ),
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(top.copy(alpha = 0.55f * strength), Color.Transparent),
                                center = Offset(size.width / 2f, 0f),
                                radius = size.height * 0.72f,
                            ),
                        )
                    }
                } else {
                    Modifier
                },
                ),
        )
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        val wide = boxWidth > boxHeight
        val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
            when {
                stage == PlayerStage.Lyrics && song != null ->
                    LyricsPanel(song, playback, lyrics, lyricsOnline, actions, stageModifier)
                stage == PlayerStage.Queue ->
                    QueuePanel(playback, songsById, likedIds, queueOrigins, actions, stageModifier)
                else -> ArtworkStage(playback, song, previousSong, nextSong, actions, stageModifier)
            }
        }
        Box(Modifier.fillMaxSize()) {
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
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                    stageContent(Modifier.fillMaxSize())
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    CloseRow(song = song, actions = actions, onMore = { sheet = PlayerSheet.More })
                    Spacer(Modifier.height(Dimens.md))
                    TrackInfo(playback, song, liked, actions)
                    OutputBadgePill()
                    com.noob.music.ui.components.LyricStrip(song, playback, lyrics, lyricStrip && stage != PlayerStage.Lyrics, lyricsOnline, actions, onClick = { stage = PlayerStage.Lyrics })
                    Spacer(Modifier.height(Dimens.md))
                    SeekSection(playback, song, actions)
                    Spacer(Modifier.height(Dimens.sm))
                    TransportRow(playback, actions)
                    Spacer(Modifier.height(Dimens.md))
                    PlayerActions(
                        sleep,
                        stage = stage,
                        onSound = actions::openEqualizer,
                        onSleep = onOpenSleep,
                        onQueue = { stage = if (stage == PlayerStage.Queue) PlayerStage.Artwork else PlayerStage.Queue },
                        onLyrics = { stage = if (stage == PlayerStage.Lyrics) PlayerStage.Artwork else PlayerStage.Lyrics },
                    )
                    Spacer(Modifier.height(Dimens.md))
                }
            }
        } else {
            // Short screens (small phones, big font scale): everything scrolls and the artwork gets
            // a fixed square, so the controls are never squeezed out of view.
            val compact = boxHeight < 640.dp
            val screenWidth = boxWidth
            val controls: @Composable () -> Unit = {
                TrackInfo(playback, song, liked, actions)
                OutputBadgePill()
                com.noob.music.ui.components.LyricStrip(song, playback, lyrics, lyricStrip && stage != PlayerStage.Lyrics, lyricsOnline, actions, onClick = { stage = PlayerStage.Lyrics })
                Spacer(Modifier.height(Dimens.md))
                SeekSection(playback, song, actions)
                Spacer(Modifier.height(Dimens.sm))
                TransportRow(playback, actions)
                Spacer(Modifier.height(Dimens.md))
                PlayerActions(
                    sleep,
                    stage = stage,
                    onSound = actions::openEqualizer,
                    onSleep = onOpenSleep,
                    onQueue = { stage = if (stage == PlayerStage.Queue) PlayerStage.Artwork else PlayerStage.Queue },
                    onLyrics = { stage = if (stage == PlayerStage.Lyrics) PlayerStage.Artwork else PlayerStage.Lyrics },
                )
                Spacer(Modifier.height(Dimens.sm))
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = Dimens.xl),
            ) {
                CloseRow(song = song, actions = actions, onMore = { sheet = PlayerSheet.More })
                if (compact) {
                    stageContent(
                        Modifier
                            .fillMaxWidth()
                            .height(screenWidth - Dimens.xl * 2)
                            .padding(vertical = Dimens.md),
                    )
                } else {
                    stageContent(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = Dimens.md),
                    )
                }
                controls()
            }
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
private fun CloseRow(song: Song?, actions: MusicActions, onMore: () -> Unit) {
    val colors = AppTheme.colors
    val downloads = LocalDownloads.current
    val saved = song?.videoId?.let { downloads.isSaved(it) } == true || song?.isDownloaded == true
    val badgeText = when {
        saved && !song?.format.isNullOrBlank() -> "Offline · ${song?.format.orEmpty().substringBefore('·').trim()}"
        saved -> "Offline"
        song?.isOnline == true -> "Streaming"
        else -> stringResource(R.string.now_playing_title)
    }
    Row(
        Modifier.fillMaxWidth().padding(top = Dimens.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconAction(
            icon = R.drawable.ic_expand_more,
            description = stringResource(R.string.cd_close_player),
            onClick = actions::back,
            size = 40.dp,
            iconSize = Dimens.iconControl,
            container = colors.surface,
            modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
        )
        Row(
            Modifier
                .clip(CircleShape)
                .background(colors.surface)
                .border(Dimens.hairline, colors.divider, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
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
                color = colors.textSecondary,
            )
        }
        IconAction(
            icon = R.drawable.ic_more,
            description = stringResource(R.string.more_title),
            onClick = onMore,
            size = 40.dp,
            iconSize = Dimens.iconControl,
            container = colors.surface,
            modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
        )
    }
}

/** Compact tappable audio-output chip (Bluetooth / Wired / Speaker) opening the system output picker. */
@Composable
private fun OutputBadgePill() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val label = remember(context) { outputDeviceLabel(context) }
    if (label.isBlank()) return
    val colors = AppTheme.colors
    Row(
        Modifier
            .padding(top = Dimens.xs)
            .clip(CircleShape)
            .background(colors.surface)
            .border(Dimens.hairline, colors.divider, CircleShape)
            .clickableScale(pressedScale = 0.96f) { openOutputPicker(context) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_headphones),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(14.dp),
        )
        AppText(
            text = label,
            style = AppTheme.type.caption,
            color = colors.textSecondary,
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

/** Big artwork that shrinks slightly while paused and can be swiped for previous / next. */
@Composable
private fun ArtworkStage(
    playback: PlaybackUi,
    song: Song?,
    previousSong: Song?,
    nextSong: Song?,
    actions: MusicActions,
    modifier: Modifier = Modifier,
) {
    val motion = AppTheme.motion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val scale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1f else 0.88f,
        animationSpec = if (motion.reduce) {
            snap()
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "artworkScale",
    )
    val flight = com.noob.music.ui.components.LocalArtworkFlight.current
    androidx.compose.runtime.SideEffect { flight?.playerScale = scale }
    val shape = RoundedCornerShape(AppTheme.corners.xLarge)
    val canNext = playback.hasNext
    val canPrevious = playback.hasPrevious

    // The new song is already showing in the neighbour slot, so once the id changes the strip
    // snaps back to centre without any visible jump.
    LaunchedEffect(song?.id) { offset.snapTo(0f) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lowRam = remember(context) {
        val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        am?.isLowRamDevice == true
    }
    val mainArtSize = if (lowRam) ArtworkSize.Large else ArtworkSize.Player
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side: Dp = minOf(maxWidth, maxHeight, Dimens.artworkMax)
        val travel = with(density) { (side + 24.dp).toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(canNext, canPrevious, travel) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = offset.value
                            scope.launch {
                                when {
                                    v < -travel * 0.3f && canNext -> {
                                        offset.animateTo(-travel, tween(motion.short))
                                        actions.next()
                                        delay(SETTLE_MS)
                                        if (offset.value != 0f) offset.animateTo(0f)
                                    }
                                    v > travel * 0.3f && canPrevious -> {
                                        offset.animateTo(travel, tween(motion.short))
                                        actions.previous()
                                        delay(SETTLE_MS)
                                        if (offset.value != 0f) offset.animateTo(0f)
                                    }
                                    else -> offset.animateTo(0f, spring())
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f, spring()) } },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            // Resist when there is no song in that direction.
                            val blocked = (delta < 0 && !canNext) || (delta > 0 && !canPrevious)
                            val step = if (blocked) delta * 0.3f else delta
                            scope.launch { offset.snapTo((offset.value + step).coerceIn(-travel, travel)) }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            ArtworkCard(previousSong, side, shape, visible = { offset.value > 1f }) { -travel + offset.value }
            Box(
                Modifier
                    .size(side)
                    .flightPlayer(flight)
                    .graphicsLayer {
                        translationX = offset.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .border(Dimens.hairline, AppTheme.colors.divider.copy(alpha = 0.45f), shape),
            ) {
                ArtworkImage(
                    uri = song?.artworkUri,
                    sizePx = mainArtSize,
                    shape = shape,
                    modifier = Modifier.fillMaxSize(),
                    seed = song?.album ?: "",
                )
            }
            ArtworkCard(nextSong, side, shape, visible = { offset.value < -1f }) { travel + offset.value }
        }
    }
}

/** A neighbouring song's artwork, positioned by [translationX]; only drawn while it is in view. */
@Composable
private fun ArtworkCard(song: Song?, side: Dp, shape: Shape, visible: () -> Boolean, translationX: () -> Float) {
    if (song == null) return
    Box(
        Modifier
            .size(side)
            .graphicsLayer {
                this.translationX = translationX()
                // Only while swiping toward this neighbour; at rest nothing peeks in from the side.
                alpha = if (visible()) 1f else 0f
                scaleX = 0.88f
                scaleY = 0.88f
            }
            .border(Dimens.hairline, AppTheme.colors.divider.copy(alpha = 0.35f), shape),
    ) {
        ArtworkImage(
            uri = song.artworkUri,
            sizePx = ArtworkSize.Cell,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
            seed = song.album,
        )
    }
}

/** How long to wait for the player to report the new song before easing the strip back. */
private const val SETTLE_MS = 900L

@Composable
private fun TrackInfo(playback: PlaybackUi, song: Song?, liked: Boolean, actions: MusicActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            com.noob.music.ui.components.MarqueeText(
                text = playback.title,
                style = AppTheme.type.headline,
            )
            Spacer(Modifier.height(Dimens.xs))
            AppText(
                text = playback.artist,
                style = AppTheme.type.body,
                color = AppTheme.colors.textSecondary,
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
            DownloadButton(song, actions)
            ToggleIconAction(
                icon = if (liked) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                description = stringResource(if (liked) R.string.cd_unlike else R.string.cd_like),
                active = liked,
                onClick = { actions.toggleLike(song.id) },
                inactiveTint = AppTheme.colors.textPrimary,
            )
        }
    }
}

/** The quick download control next to the heart: download, progress (tap cancels) or saved. */
@Composable
private fun DownloadButton(song: Song, actions: MusicActions) {
    val videoId = song.videoId ?: return
    val downloads = LocalDownloads.current
    val colors = AppTheme.colors
    val item = downloads.item(videoId)
    val cancelLabel = stringResource(R.string.menu_cancel_download)
    when {
        downloads.isSaved(videoId) -> IconAction(
            icon = R.drawable.ic_check,
            description = stringResource(R.string.cd_downloaded),
            onClick = {},
            tint = colors.accent,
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
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.accent,
                    trackColor = colors.divider,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.accent,
                    trackColor = colors.divider,
                )
            }
        }
        else -> IconAction(
            icon = R.drawable.ic_download,
            description = stringResource(R.string.cd_download, song.title),
            onClick = { actions.downloadSong(song) },
        )
    }
}

/** Owns the position polling so only the seek bar recomposes while playing. */
@Composable
private fun SeekSection(playback: PlaybackUi, song: Song?, actions: MusicActions) {
    val position = rememberPlaybackPosition(playback.mediaId, playback.isPlaying, actions::position)
    val duration = if (playback.durationMs > 0L) playback.durationMs else song?.durationMs ?: 0L
    SeekBar(
        positionMs = position.longValue,
        durationMs = duration,
        onSeek = { target ->
            actions.seekTo(target)
            position.longValue = target
        },
    )
}

@Composable
private fun TransportRow(playback: PlaybackUi, actions: MusicActions) {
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
    val colors = AppTheme.colors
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
        )
        IconAction(
            icon = R.drawable.ic_skip_previous,
            description = stringResource(R.string.cd_previous),
            onClick = actions::previous,
            size = 48.dp,
            iconSize = Dimens.iconTransport,
            tint = colors.textPrimary,
        )
        // Signature Hardware Deck pill Play/Pause control (82x52dp CircleShape).
        Box(
            Modifier
                .width(82.dp)
                .height(52.dp)
                .clickableScale(pressedScale = 0.95f, onClick = actions::togglePlayPause)
                .clip(CircleShape)
                .background(colors.accent)
                .focusRing(CircleShape)
                .semantics { contentDescription = playPauseLabel },
            contentAlignment = Alignment.Center,
        ) {
            if (playback.isBuffering) {
                CircularProgressIndicator(
                    color = colors.onAccent,
                    trackColor = Color.Transparent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Crossfade(
                    targetState = playback.isPlaying,
                    animationSpec = tween(AppTheme.motion.short, easing = AppTheme.motion.easing),
                    label = "deckPlayPause",
                ) { isPlaying ->
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        IconAction(
            icon = R.drawable.ic_skip_next,
            description = stringResource(R.string.cd_next),
            onClick = actions::next,
            enabled = playback.hasNext,
            size = 48.dp,
            iconSize = Dimens.iconTransport,
            tint = colors.textPrimary,
        )
        ToggleIconAction(
            icon = repeatIcon,
            description = repeatDescription,
            active = playback.repeatMode != Player.REPEAT_MODE_OFF,
            onClick = actions::cycleRepeat,
        )
    }
}

/** Lyrics, sound, sleep timer and queue inside one matching CircleShape capsule (mirrors Split Pill nav). */
@Composable
private fun PlayerActions(
    sleep: SleepState,
    stage: PlayerStage,
    onSound: () -> Unit,
    onSleep: () -> Unit,
    onQueue: () -> Unit,
    onLyrics: () -> Unit,
) {
    val colors = AppTheme.colors
    val sleepLabel = when (sleep.mode) {
        SleepMode.Timer -> formatTime(sleep.remainingMs)
        SleepMode.EndOfTrack -> stringResource(R.string.sleep_end_short)
        SleepMode.Off -> stringResource(R.string.player_sleep)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surface)
            .border(Dimens.hairline, colors.divider, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerAction(R.drawable.ic_lyrics, stringResource(R.string.player_lyrics), stage == PlayerStage.Lyrics, onLyrics, Modifier.weight(1f))
        PlayerAction(R.drawable.ic_equalizer, stringResource(R.string.player_sound), false, onSound, Modifier.weight(1f))
        PlayerAction(R.drawable.ic_timer, sleepLabel, sleep.mode != SleepMode.Off, onSleep, Modifier.weight(1f))
        PlayerAction(R.drawable.ic_queue, stringResource(R.string.player_queue), stage == PlayerStage.Queue, onQueue, Modifier.weight(1f))
    }
}

@Composable
private fun PlayerAction(
    @androidx.annotation.DrawableRes icon: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val iconTint = if (active) colors.accent else colors.textSecondary
    val textColor = if (active) colors.textPrimary else colors.textSecondary
    Row(
        modifier
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(if (active) colors.surfaceHigh else Color.Transparent)
            .clickableScale(onClick = onClick)
            .focusRing(CircleShape)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        AppText(label, AppTheme.type.caption, color = textColor)
    }
}
