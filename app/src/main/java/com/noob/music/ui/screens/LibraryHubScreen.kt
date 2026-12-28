package com.noob.music.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.ui.MusicActions
import com.noob.music.ui.components.AppText
import com.noob.music.ui.components.IconAction
import com.noob.music.ui.components.LocalBottomInset
import com.noob.music.ui.components.clickableScale
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

/**
 * The Library tab: clean grouped cards for playlists, subscriptions, favourites, history,
 * offline downloads, and Spotify import.
 */
@Composable
fun LibraryHubScreen(actions: MusicActions) {
    val colors = AppTheme.colors
    var importDialog by remember { mutableStateOf(false) }
    if (importDialog) {
        SpotifyImportDialog(
            onImport = { link ->
                importDialog = false
                actions.importSpotify(link)
            },
            onDismiss = { importDialog = false },
        )
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = Dimens.lg, start = Dimens.screenEdge, end = Dimens.sm, bottom = Dimens.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(R.string.lib_title),
                style = AppTheme.type.display,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconAction(
                icon = R.drawable.ic_settings,
                description = stringResource(R.string.cd_settings),
                onClick = actions::openSettings,
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.screenEdge,
                end = Dimens.screenEdge,
                top = Dimens.md,
                bottom = Dimens.xl + LocalBottomInset.current,
            ),
        ) {
            item(key = "collection") {
                val cardShape = RoundedCornerShape(Dimens.radiusLarge)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surface)
                        .border(Dimens.hairline, colors.divider, cardShape),
                ) {
                    HubRow(R.drawable.ic_queue, R.string.lib_playlists, actions::openPlaylists)
                    HubDivider()
                    HubRow(R.drawable.ic_favorite, R.string.lib_favorites, actions::openFavourites)
                    HubDivider()
                    HubRow(R.drawable.ic_person, R.string.lib_subscriptions, actions::openSubscriptions)
                    HubDivider()
                    HubRow(R.drawable.ic_history, R.string.lib_recent, actions::openHistory)
                    HubDivider()
                    HubRow(R.drawable.ic_download, R.string.lib_downloads, actions::openDownloads)
                }
            }
            item(key = "tools_spacer") {
                Spacer(Modifier.height(Dimens.lg))
            }
            item(key = "tools") {
                val cardShape = RoundedCornerShape(Dimens.radiusLarge)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surface)
                        .border(Dimens.hairline, colors.divider, cardShape),
                ) {
                    HubRow(R.drawable.ic_playlist_add, R.string.lib_spotify_import) { importDialog = true }
                }
            }
        }
    }
}

@Composable
private fun HubDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 68.dp),
        thickness = Dimens.hairline,
        color = AppTheme.colors.divider,
    )
}

@Composable
private fun HubRow(@DrawableRes icon: Int, title: Int, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickableScale(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = Dimens.lg, vertical = Dimens.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(Dimens.radiusMedium))
                .background(colors.surfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.iconInline),
            )
        }
        Spacer(Modifier.width(Dimens.md))
        AppText(
            text = stringResource(title),
            style = AppTheme.type.bodyStrong,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(Dimens.iconInline),
        )
    }
}
