package com.noob.music.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import com.noob.music.ui.glass.glassSurface
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

/**
 * Draws the focus ring token around a focusable control. Must be placed BEFORE .clickable()
 * in the modifier chain, because onFocusChanged observes the focus target that follows it.
 */
fun Modifier.focusRing(shape: Shape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val ring = AppTheme.colors.focusRing
    this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(Dimens.focusRingWidth, ring, shape) else Modifier)
}

/**
 * Clickable whose only press feedback is a small spring scale (skipped with reduce-motion).
 *
 * No indication is drawn on purpose. The default Material ripple is painted on the clickable's own
 * rectangular bounds, and the clip / background modifiers that follow it in the chain do not clip
 * it, so it showed up as a grey rectangle behind round buttons. Put it first in the chain; clip /
 * background / focusRing come after it.
 *
 * [onLongClick] uses combinedClickable. Never add a separate detectTapGestures for long-press next
 * to a click: it consumes the tap and the click never fires (the Home "song does not play" bug).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.clickableScale(
    enabled: Boolean = true,
    role: Role = Role.Button,
    pressedScale: Float = 0.96f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = AppTheme.motion
    val appHaptics = LocalAppHaptics.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reduce) pressedScale else 1f,
        animationSpec = tween(durationMillis = motion.short, easing = motion.easing),
        label = "pressScale",
    )
    val holder = remember { CoordsHolder() }
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onGloballyPositioned { holder.coords = it }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
            onLongClick = onLongClick?.let { long ->
                {
                    MenuAnchor.record(holder.coords)
                    appHaptics.longPress()
                    long()
                }
            },
            onClick = {
                // A menu opened by this click appears next to this element (see MenuAnchor).
                MenuAnchor.record(holder.coords)
                appHaptics.tap()
                onClick()
            },
        )
}

/** Text with an explicit colour and a single-line ellipsis by default. */
@Composable
fun AppText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colors.textPrimary,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
    )
}

/**
 * One-line text that scrolls sideways (marquee) when it is wider than its space, e.g. a very long
 * song title; short text stays still. The edges clip, no ellipsis.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colors.textPrimary,
    textAlign: TextAlign? = null,
) {
    // Reduce motion: no scrolling text, the title is cut with an ellipsis instead.
    val reduce = AppTheme.motion.reduce
    // Avoids an expensive CompositingStrategy.Offscreen saveLayer every frame on low-end GPUs.
    Text(
        text = text,
        modifier = if (reduce) {
            modifier
        } else {
            modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1_500, velocity = 40.dp)
        },
        color = color,
        style = style,
        maxLines = 1,
        softWrap = !reduce,
        overflow = if (reduce) TextOverflow.Ellipsis else TextOverflow.Clip,
        textAlign = textAlign,
    )
}

/** Icon-only button. The hit area is [size] (48dp minimum), the glyph is [iconSize]. */
@Composable
fun IconAction(
    @DrawableRes icon: Int,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AppTheme.colors.textPrimary,
    enabled: Boolean = true,
    container: Color = Color.Transparent,
    size: Dp = Dimens.touchTarget,
    iconSize: Dp = Dimens.iconControl,
    /** Liquid-glass disc behind the glyph (solid [container] when glass is off). */
    glass: Boolean = false,
) {
    val shownTint = if (enabled) tint else tint.copy(alpha = 0.38f)
    Box(
        modifier = modifier
            .size(size)
            .clickableScale(enabled = enabled, pressedScale = 0.88f, onClick = onClick)
            .then(
                if (glass) {
                    Modifier.glassSurface(CircleShape, fallback = container)
                } else {
                    Modifier.clip(CircleShape).background(container)
                },
            )
            .focusRing(CircleShape)
            .semantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = shownTint,
        )
    }
}

/**
 * Shuffle / repeat style toggle. The active state is the accent colour AND a dot under the glyph,
 * plus the spoken description, so it never relies on colour alone.
 */
@Composable
fun ToggleIconAction(
    @DrawableRes icon: Int,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inactiveTint: Color = AppTheme.colors.textSecondary,
    glass: Boolean = false,
) {
    val colors = AppTheme.colors
    val tint by animateColorAsState(
        targetValue = if (active) colors.accent else inactiveTint,
        animationSpec = tween(AppTheme.motion.short),
        label = "toggleTint",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        IconAction(
            icon = icon,
            description = description,
            onClick = onClick,
            tint = tint,
            iconSize = 26.dp,
            glass = glass,
        )
        if (active) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

/** Primary call to action: high-contrast neutral pill button (unslop dark/light craft). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    description: String? = null,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(AppTheme.corners.medium)
    Row(
        modifier = modifier
            .heightIn(min = Dimens.touchTarget)
            .clickableScale(pressedScale = 0.97f, onClick = onClick)
            .clip(shape)
            .background(colors.textPrimary)
            .focusRing(shape)
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = Dimens.xl, vertical = Dimens.md),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = colors.canvas,
                modifier = Modifier.size(Dimens.iconControl),
            )
            Spacer(Modifier.size(Dimens.sm))
        }
        AppText(text, AppTheme.type.label, color = colors.canvas)
    }
}

/** Secondary action: quiet raised surface with hairline border. */
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    description: String? = null,
    accent: Boolean = false,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(AppTheme.corners.medium)
    val bg = if (accent) colors.textPrimary else colors.surfaceRaised
    val ink = if (accent) colors.canvas else colors.textPrimary
    Row(
        modifier = modifier
            .heightIn(min = Dimens.touchTarget)
            .clickableScale(pressedScale = 0.97f, onClick = onClick)
            .clip(shape)
            .background(bg)
            .then(if (accent) Modifier else Modifier.border(Dimens.hairline, colors.divider, shape))
            .focusRing(shape)
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = Dimens.lg, vertical = Dimens.md),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(Dimens.iconInline),
            )
            Spacer(Modifier.size(Dimens.sm))
        }
        AppText(text, AppTheme.type.label, color = ink)
    }
}

/** Selectable chip: crisp nested radius, quiet surface step when unselected. */
@Composable
fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(AppTheme.corners.medium)
    val bg by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.surfaceRaised,
        animationSpec = tween(AppTheme.motion.short, easing = AppTheme.motion.easing),
        label = "chipBg",
    )
    Box(
        modifier = modifier
            .heightIn(min = Dimens.chipHeight)
            .clickableScale(role = Role.Tab, pressedScale = 0.97f, onClick = onClick)
            .clip(shape)
            .background(bg)
            .then(if (selected) Modifier else Modifier.border(Dimens.hairline, colors.divider, shape))
            .focusRing(shape)
            .semantics { this.selected = selected }
            .padding(horizontal = Dimens.md),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            style = AppTheme.type.label,
            color = if (selected) colors.canvas else colors.textSecondary,
        )
    }
}

/** Round play / pause button: signature warm amber focal fill with high-contrast glyph. */
@Composable
fun PlayPauseButton(
    playing: Boolean,
    buffering: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.playButton,
) {
    val colors = AppTheme.colors
    val label = stringResource(if (playing) R.string.cd_pause else R.string.cd_play)
    Box(
        modifier = modifier
            .size(size)
            .clickableScale(pressedScale = 0.95f, onClick = onClick)
            .clip(CircleShape)
            .background(colors.accent)
            .focusRing(CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (buffering) {
            androidx.compose.material3.CircularProgressIndicator(
                color = colors.onAccent,
                trackColor = Color.Transparent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(size * 0.44f),
            )
        } else {
            Crossfade(
                targetState = playing,
                animationSpec = tween(AppTheme.motion.short, easing = AppTheme.motion.easing),
                label = "playPause",
            ) { isPlaying ->
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(size * 0.52f),
                )
            }
        }
    }
}

/**
 * Seek bar drawn on a canvas: rounded track that thickens while dragging, brand-gradient progress,
 * round thumb, elapsed and remaining time. While dragging, the labels follow the finger and the
 * player is only seeked on release. Exposed to accessibility as an adjustable progress bar.
 */
@Composable
fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    trackColor: Color = AppTheme.colors.textPrimary.copy(alpha = 0.2f),
) {
    val colors = AppTheme.colors
    val type = AppTheme.type
    val haptics = LocalAppHaptics.current
    val enabled = durationMs > 0L

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableIntStateOf(1) }

    val fraction = when {
        dragging -> dragFraction
        enabled -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        else -> 0f
    }
    val shownMs = if (dragging) (dragFraction * durationMs).toLong() else positionMs
    val unknown = stringResource(R.string.time_unknown)
    val elapsed = formatTime(shownMs)
    val remaining = if (enabled) "-" + formatTime((durationMs - shownMs).coerceAtLeast(0L)) else unknown
    val total = if (enabled) formatTime(durationMs) else unknown
    val seekLabel = stringResource(R.string.seek_label)
    val seekState = stringResource(R.string.seek_state, elapsed, total)

    val trackHeight by animateDpAsState(
        targetValue = if (dragging) Dimens.seekTrackActive else Dimens.seekTrack,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seekTrack",
    )
    val accentColor = colors.accent

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dimens.seekTouchHeight)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .pointerInput(enabled, durationMs) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val f = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((f * durationMs).toLong())
                    }
                }
                .pointerInput(enabled, durationMs) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            haptics.seekTick()
                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragging = false
                            onSeek((dragFraction * durationMs).toLong())
                        },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        },
                    )
                }
                .semantics {
                    contentDescription = seekLabel
                    stateDescription = seekState
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    setProgress { target ->
                        if (!enabled) {
                            false
                        } else {
                            onSeek((target.coerceIn(0f, 1f) * durationMs).toLong())
                            true
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(Dimens.seekTouchHeight)) {
                val thumbRadius = 0f // no drag handle; the track thickens while dragging
                val h = trackHeight.toPx()
                val left = thumbRadius
                val usable = (this.size.width - thumbRadius * 2f).coerceAtLeast(1f)
                val top = (this.size.height - h) / 2f
                val radius = CornerRadius(h / 2f)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, top),
                    size = Size(usable, h),
                    cornerRadius = radius,
                )
                val active = usable * fraction
                if (active > 0f) {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(left, top),
                        size = Size(active, h),
                        cornerRadius = radius,
                    )
                }
                if (dragging && enabled) {
                    drawCircle(
                        color = accentColor,
                        radius = (h * 0.95f).coerceAtLeast(6.dp.toPx()),
                        center = Offset(left + active, this.size.height / 2f),
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.xs),
        ) {
            AppText(elapsed, type.numeric, color = colors.textSecondary)
            Spacer(Modifier.weight(1f))
            AppText(remaining, type.numeric, color = colors.textSecondary)
        }
    }
}

