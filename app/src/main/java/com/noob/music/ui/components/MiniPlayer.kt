package com.noob.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.data.ArtworkSize
import com.noob.music.data.Song
import com.noob.music.playback.PlaybackUi
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * C-01. Floating card above the bottom navigation, tinted with the artwork colour.
 * Tap the body to open Now Playing; swipe sideways to skip; play/pause and next are separate 48dp-class
 * targets. The progress line at the bottom is decorative.
 */
@Composable
fun MiniPlayer(
    playback: PlaybackUi,
    song: Song?,
    position: () -> Long,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    /** Inside the nav bar: the bar supplies the glass / shape through [modifier]; no own card chrome. */
    bare: Boolean = false,
    /** Collapsed form (nav bar scrolled away): artwork + play/pause only. */
    compact: Boolean = false,
    /** Vertical offset in px while it drops in after Now Playing closes (0 = rest, negative = above). Draw phase. */
    drop: () -> Float = { 0f },
    /** Dragging the card up opens Now Playing: finger movement in px (negative = up), then release velocity px/s. */
    onSheetDrag: (Float) -> Unit = {},
    onSheetRelease: (Float) -> Unit = {},
) {
    val colors = AppTheme.colors
    val type = AppTheme.type
    val motion = AppTheme.motion

    // Position is polled here, so only this composable recomposes twice a second.
    var positionMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playback.mediaId, playback.isPlaying) {
        positionMs = position()
        if (playback.isPlaying) {
            while (isActive) {
                delay(500L)
                positionMs = position()
            }
        }
    }

    val tint = rememberArtworkTint(song?.artworkUri)
    val base = colors.surface
    val background by animateColorAsState(
        targetValue = if (tint != null) lerp(base, tint, if (colors.isDark) 0.14f else 0.10f) else base,
        animationSpec = tween(motion.ambient, easing = motion.easing),
        label = "miniTint",
    )

    val duration = if (playback.durationMs > 0L) playback.durationMs else song?.durationMs ?: 0L
    val progress = if (duration > 0L) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val description = stringResource(
        if (playback.isPlaying) R.string.mini_playing else R.string.mini_paused,
        playback.title,
        playback.artist,
    )
    val nextLabel = stringResource(R.string.cd_next)
    val previousLabel = stringResource(R.string.cd_previous)
    val shape = CircleShape
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val travelPx = with(density) { 160.dp.toPx() }
    val thresholdPx = with(density) { 56.dp.toPx() }
    // Rubber-band stretch toward the finger while swiping to change song: -1..1 (sign = direction).
    val latestSheetDrag by androidx.compose.runtime.rememberUpdatedState(onSheetDrag)
    val latestSheetRelease by androidx.compose.runtime.rememberUpdatedState(onSheetRelease)
    val sheetDrag = androidx.compose.foundation.gestures.rememberDraggableState { latestSheetDrag(it) }
    val sheetDragModifier = Modifier.draggable(
        state = sheetDrag,
        orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
        onDragStopped = { latestSheetRelease(it) },
    )
    val flight = LocalArtworkFlight.current
    val stretch = remember { Animatable(0f) }
    val stretchSpring = com.noob.music.ui.motion.MotionSpecs.stretchSpring<Float>()

    if (compact) {
        Row(
            modifier
                .then(sheetDragModifier)
                .graphicsLayer {
                    val d = drop()
                    translationY = d
                    alpha = (1f + d / (com.noob.music.ui.motion.MotionTokens.MiniDropDp * this.density)).coerceIn(0f, 1f)
                }
                .clickableScale(pressedScale = 0.97f, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = Dimens.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.sm),
        ) {
            ArtworkImage(
                uri = song?.artworkUri,
                sizePx = ArtworkSize.Row,
                shape = RoundedCornerShape(AppTheme.corners.medium),
                modifier = Modifier.size(36.dp).flightMini(flight),
                seed = song?.album ?: "",
            )
            PlayPauseButton(
                playing = playback.isPlaying,
                buffering = playback.isBuffering,
                onClick = onTogglePlay,
                size = 40.dp,
            )
        }
        return
    }

    Box(
        Modifier
            .then(sheetDragModifier)
            .graphicsLayer {
                // Expands toward the finger: the edge opposite the drag stays put, the card grows ~4.5% sideways
                // and gets a hair thinner, like a stretched liquid. Reduce Motion: no stretch.
                val d = drop()
                translationY = d
                alpha = (1f + d / (com.noob.music.ui.motion.MotionTokens.MiniDropDp * this.density)).coerceIn(0f, 1f)
                val k = if (motion.reduce) 0f else stretch.value
                scaleX = 1f + com.noob.music.ui.motion.MotionTokens.MiniStretch * kotlin.math.abs(k)
                scaleY = 1f - com.noob.music.ui.motion.MotionTokens.MiniStretchThin * kotlin.math.abs(k)
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (k < 0f) 1f else 0f, 0.5f)
            }
            .then(if (bare) modifier.clip(shape) else {
            modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.lg, vertical = Dimens.xs)
                .clip(shape)
                .background(background)
                .border(Dimens.hairline, colors.divider, shape)
        }),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(Dimens.miniPlayerHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    // Gestures stay on the fixed outer layer; only the content below is moved.
                    .pointerInput(playback.hasNext, playback.hasPrevious) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val v = offsetX.value
                                scope.launch { stretch.animateTo(0f, stretchSpring) }
                                scope.launch {
                                    when {
                                        v < -thresholdPx && playback.hasNext -> {
                                            offsetX.animateTo(-travelPx, tween(com.noob.music.ui.motion.MotionTokens.SwipeOutMs))
                                            onNext()
                                            offsetX.snapTo(travelPx)
                                            offsetX.animateTo(0f, tween(com.noob.music.ui.motion.MotionTokens.SwipeInMs))
                                        }
                                        v > thresholdPx && playback.hasPrevious -> {
                                            offsetX.animateTo(travelPx, tween(com.noob.music.ui.motion.MotionTokens.SwipeOutMs))
                                            onPrevious()
                                            offsetX.snapTo(-travelPx)
                                            offsetX.animateTo(0f, tween(com.noob.music.ui.motion.MotionTokens.SwipeInMs))
                                        }
                                        else -> offsetX.animateTo(0f, spring())
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { offsetX.animateTo(0f, spring()) }
                                scope.launch { stretch.animateTo(0f, stretchSpring) }
                            },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                val blocked = (delta < 0 && !playback.hasNext) || (delta > 0 && !playback.hasPrevious)
                                val step = if (blocked) delta * 0.3f else delta
                                scope.launch {
                                    offsetX.snapTo((offsetX.value + step).coerceIn(-travelPx, travelPx))
                                    stretch.snapTo(com.noob.music.ui.motion.MotionMath.stretchFor(offsetX.value, thresholdPx))
                                }
                            },
                        )
                    }
                    .graphicsLayer {
                        translationX = offsetX.value
                        alpha = 1f - (kotlin.math.abs(offsetX.value) / travelPx).coerceIn(0f, 1f) * 0.8f
                    }
                    .focusRing(shape)
                    .clickableScale(pressedScale = 0.99f, onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = description
                        customActions = listOf(
                            CustomAccessibilityAction(nextLabel) { onNext(); true },
                            CustomAccessibilityAction(previousLabel) { onPrevious(); true },
                        )
                    }
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    uri = song?.artworkUri,
                    sizePx = ArtworkSize.Row,
                    shape = CircleShape,
                    modifier = Modifier.size(42.dp).flightMini(flight),
                    seed = song?.album ?: "",
                )
                Spacer(Modifier.width(Dimens.md))
                Column(Modifier.weight(1f)) {
                    MarqueeText(text = playback.title, style = type.bodyStrong)
                    AppText(
                        text = playback.artist,
                        style = type.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            IconAction(
                icon = R.drawable.ic_skip_next,
                description = nextLabel,
                onClick = onNext,
                enabled = playback.hasNext,
                tint = colors.textSecondary,
                size = 40.dp,
            )
            RingPlayPauseButton(
                playing = playback.isPlaying,
                buffering = playback.isBuffering,
                progress = progress,
                onClick = onTogglePlay,
            )
            Spacer(Modifier.width(8.dp))
        }
    }
}

/** Circular play/pause control framed by a crisp 2.2dp amber progress ring (unslop Matching Capsule). */
@Composable
private fun RingPlayPauseButton(
    playing: Boolean,
    buffering: Boolean,
    progress: Float,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val label = stringResource(if (playing) R.string.cd_pause else R.string.cd_play)
    Box(
        Modifier
            .size(Dimens.touchTarget)
            .focusRing(CircleShape)
            .clickableScale(pressedScale = 0.94f, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = 2.2.dp.toPx()
            val inset = strokePx / 2f + 1.dp.toPx()
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = colors.divider,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )
            if (progress > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.textPrimary),
            contentAlignment = Alignment.Center,
        ) {
            if (buffering) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = colors.canvas,
                    trackColor = Color.Transparent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                androidx.compose.material3.Icon(
                    painter = androidx.compose.ui.res.painterResource(
                        if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                    ),
                    contentDescription = null,
                    tint = colors.canvas,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
