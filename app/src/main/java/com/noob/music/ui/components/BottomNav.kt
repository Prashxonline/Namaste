package com.noob.music.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.ui.Destination
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

private class RailTab(
    val destination: Destination,
    val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val iconSelected: Int,
)

private val Tabs = listOf(
    RailTab(Destination.Home, R.string.nav_home, R.drawable.ic_home_outline, R.drawable.ic_home),
    RailTab(Destination.Search, R.string.nav_search, R.drawable.ic_search, R.drawable.ic_search),
    RailTab(Destination.Library, R.string.nav_library_hub, R.drawable.ic_library_outline, R.drawable.ic_library),
)

/** Unslop Split Pill + Search Circle bottom navigation (Home + Downloads capsule, Search button on right). */
@Composable
fun SolidBottomNav(
    selected: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val haptics = LocalAppHaptics.current
    val capsuleTabs = remember { Tabs.filter { it.destination != Destination.Search } }
    val searchSelected = selected == Destination.Search
    val barHeight = 56.dp

    Row(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = Dimens.lg, end = Dimens.lg, bottom = Dimens.sm, top = Dimens.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(barHeight)
                .clip(CircleShape)
                .background(colors.surface)
                .border(Dimens.hairline, colors.divider, CircleShape)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            capsuleTabs.forEach { tab ->
                val isSelected = tab.destination == selected
                PillNavItem(
                    label = stringResource(tab.label),
                    icon = tab.icon,
                    iconSelected = tab.iconSelected,
                    selected = isSelected,
                    onClick = { onSelect(tab.destination) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        Box(
            Modifier
                .size(barHeight)
                .clip(CircleShape)
                .background(if (searchSelected) colors.accent else colors.surface)
                .border(
                    width = if (searchSelected) 0.dp else Dimens.hairline,
                    color = colors.divider,
                    shape = CircleShape,
                )
                .selectable(
                    selected = searchSelected,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Tab,
                    onClick = {
                        haptics.tab()
                        onSelect(Destination.Search)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.nav_search),
                tint = if (searchSelected) colors.onAccent else colors.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PillNavItem(
    label: String,
    @DrawableRes icon: Int,
    @DrawableRes iconSelected: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val motion = AppTheme.motion
    val haptics = LocalAppHaptics.current
    val bg by animateColorAsState(
        targetValue = if (selected) colors.surfaceHigh else Color.Transparent,
        animationSpec = tween(motion.short, easing = motion.easing),
        label = "pillNavBg",
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(motion.short, easing = motion.easing),
        label = "pillNavTint",
    )
    Row(
        modifier
            .clip(CircleShape)
            .background(bg)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.tab()
                    onClick()
                },
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (selected) iconSelected else icon),
            contentDescription = null,
            tint = if (selected) colors.textPrimary else contentTint,
            modifier = Modifier.size(Dimens.iconInline),
        )
        Spacer(Modifier.width(Dimens.xs + 2.dp))
        AppText(
            text = label,
            style = AppTheme.type.label,
            color = contentTint,
        )
    }
}

@Composable
private fun NavItem(
    label: String,
    @DrawableRes icon: Int,
    @DrawableRes iconSelected: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val motion = AppTheme.motion
    val haptics = LocalAppHaptics.current
    val tint by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(motion.short, easing = motion.easing),
        label = "navTint",
    )
    Column(
        modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.tab()
                    onClick()
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(if (selected) iconSelected else icon),
            contentDescription = null,
            tint = if (selected) colors.accent else tint,
            modifier = Modifier.size(Dimens.iconControl),
        )
        AppText(
            text = label,
            style = AppTheme.type.caption,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (selected) {
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .width(16.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(colors.accent),
            )
        }
    }
}

/** Landscape / tablet variant: the same tabs as a vertical rail on the left edge. */
@Composable
fun NavRail(
    selected: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val outerShape = RoundedCornerShape(AppTheme.corners.large)
    val innerShape = RoundedCornerShape(AppTheme.corners.medium)
    Column(
        modifier
            .padding(start = Dimens.md)
            .width(NavRailWidth)
            .clip(outerShape)
            .background(colors.surface)
            .border(Dimens.hairline, colors.divider, outerShape)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Tabs.forEach { tab ->
            val isSelected = tab.destination == selected
            Box(
                Modifier
                    .height(60.dp)
                    .width(NavRailWidth - 8.dp)
                    .clip(innerShape)
                    .background(if (isSelected) colors.surfaceHigh else Color.Transparent),
            ) {
                NavItem(
                    label = stringResource(tab.label),
                    icon = tab.icon,
                    iconSelected = tab.iconSelected,
                    selected = isSelected,
                    onClick = { onSelect(tab.destination) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Width of [NavRail] plus its start margin, for screens that make room for it. */
val NavRailWidth = 72.dp
val NavRailInset = NavRailWidth + Dimens.md + Dimens.sm
