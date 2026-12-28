package com.noob.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.noob.music.R
import com.noob.music.data.Song
import com.noob.music.data.SortOrder
import com.noob.music.data.Visible
import com.noob.music.data.Playlist
import com.noob.music.playback.PlaybackUi
import com.noob.music.data.DownloadError
import com.noob.music.data.DownloadItem
import com.noob.music.data.DownloadStatus
import com.noob.music.ui.Destination
import com.noob.music.ui.DownloadsUi
import com.noob.music.ui.components.LocalSheetHost
import com.noob.music.ui.components.SheetAction
import com.noob.music.ui.components.SheetRequest
import com.noob.music.ui.MusicActions
import com.noob.music.ui.ViewState
import com.noob.music.ui.components.LocalBottomInset
import com.noob.music.ui.components.AppText
import com.noob.music.ui.components.FloatingBackButton
import com.noob.music.ui.components.ArtistRow
import com.noob.music.ui.components.EmptyState
import com.noob.music.ui.components.GradientButton
import com.noob.music.ui.components.IconAction
import com.noob.music.ui.components.SongRow
import com.noob.music.ui.components.TonalButton
import com.noob.music.ui.components.songCountText
import com.noob.music.ui.theme.AppTheme
import com.noob.music.ui.theme.Dimens

/**
 * S-04. Downloads (the Library tab, F-110): every song saved inside the app, as Songs / Artists /
 * Liked, with sort and an alphabet fast-scroller. Unfinished downloads sit above the list with their
 * progress. Long-press starts a multi-selection (F-100) with a bottom action bar.
 */
@Composable
fun LibraryScreen(
    view: ViewState,
    visible: Visible,
    playback: PlaybackUi,
    liked: Set<Long>,
    songsById: Map<Long, Song>,
    playlists: List<Playlist>,
    downloads: DownloadsUi,
    actions: MusicActions,
    /** The Favourites page: every liked song instead of the downloaded ones. */
    favourites: List<Song> = emptyList(),
    isFavourites: Boolean = false,
) {
    // The title, tabs and unfinished downloads are the first item of the list, so they scroll away;
    // only the glass back button stays where it is (same as the artist and playlist pages).
    val header: @Composable () -> Unit = {
        Column {
            LibraryHeader(view, actions, isFavourites)
            ActiveDownloads(downloads.active, actions)
        }
    }
    Box(Modifier.fillMaxSize()) {
        LibraryContent(view, visible, playback, liked, songsById, playlists, downloads, actions, header, favourites, isFavourites)
        FloatingBackButton(actions::back)
    }
}

@Composable
private fun LibraryHeader(view: ViewState, actions: MusicActions, isFavourites: Boolean) {
    val colors = AppTheme.colors
    Column(Modifier.statusBarsPadding()) {
        // Room for the fixed glass back button; the title sits below it and scrolls with the page.
        Spacer(Modifier.height(Dimens.touchTarget + Dimens.sm))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Dimens.screenEdge, end = Dimens.screenEdge, top = Dimens.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            AppText(
                text = stringResource(if (isFavourites) R.string.lib_favorites else R.string.title_downloads),
                style = AppTheme.type.display,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(Dimens.hairline, colors.divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SortSheetButton(view.sort, actions::setSort)
            }
            IconAction(
                icon = R.drawable.ic_queue,
                description = stringResource(R.string.pl_title),
                onClick = actions::openPlaylists,
                size = 40.dp,
                iconSize = Dimens.iconInline,
                container = colors.surface,
                modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
            )
            IconAction(
                icon = R.drawable.ic_settings,
                description = stringResource(R.string.cd_settings),
                onClick = actions::openSettings,
                size = 40.dp,
                iconSize = Dimens.iconInline,
                container = colors.surface,
                modifier = Modifier.border(Dimens.hairline, colors.divider, CircleShape),
            )
        }
        Spacer(Modifier.height(Dimens.md))
    }
}

/** The sort button opens a bottom sheet (F-109), never a dropdown. */
@Composable
private fun SortSheetButton(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    val host = LocalSheetHost.current
    val titleLabel = stringResource(R.string.sort_title)
    val artistLabel = stringResource(R.string.sort_artist)
    val recentLabel = stringResource(R.string.sort_recent)
    val heading = stringResource(R.string.cd_sort)
    IconAction(
        icon = R.drawable.ic_sort,
        description = heading,
        onClick = {
            host.show(
                SheetRequest(
                    title = heading,
                    actions = SortOrder.values().map { order ->
                        SheetAction(
                            label = when (order) {
                                SortOrder.Title -> titleLabel
                                SortOrder.Artist -> artistLabel
                                SortOrder.Recent -> recentLabel
                            },
                            icon = if (order == sort) R.drawable.ic_check else null,
                            onClick = { onSort(order) },
                        )
                    },
                ),
            )
        },
    )
}

/** Unfinished downloads: grouped hairline card with circular amber progress rings matching MiniPlayer. */
@Composable
private fun ActiveDownloads(items: List<DownloadItem>, actions: MusicActions) {
    if (items.isEmpty()) return
    val colors = AppTheme.colors
    val cardShape = RoundedCornerShape(AppTheme.corners.large)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenEdge, vertical = Dimens.sm)
            .clip(cardShape)
            .background(colors.surface)
            .border(Dimens.hairline, colors.divider, cardShape),
    ) {
        val shown = items.take(4)
        shown.forEachIndexed { index, item ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 58.dp)
                        .height(Dimens.hairline)
                        .background(colors.divider),
                )
            }
            val failed = item.status == DownloadStatus.Failed
            val status = when {
                failed -> stringResource(
                    when (item.error) {
                        DownloadError.WifiOnly -> R.string.dl_err_wifi
                        DownloadError.NoSpace -> R.string.dl_err_space
                        DownloadError.Unavailable -> R.string.dl_err_unavailable
                        else -> R.string.dl_err_network
                    },
                )
                item.status == DownloadStatus.Queued -> stringResource(R.string.dl_status_queued)
                item.progress >= 0f -> stringResource(R.string.dl_status_percent, (item.progress * 100).toInt())
                else -> stringResource(R.string.dl_status_starting)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = Dimens.md, end = Dimens.xs, top = Dimens.xs, bottom = Dimens.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    if (!failed) {
                        if (item.progress >= 0f) {
                            CircularProgressIndicator(
                                progress = { item.progress },
                                modifier = Modifier.size(30.dp),
                                color = colors.accent,
                                trackColor = colors.divider,
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = colors.accent,
                                trackColor = colors.divider,
                                strokeWidth = 2.5.dp,
                            )
                        }
                    } else {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.error.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppText("!", AppTheme.type.label, color = colors.error)
                        }
                    }
                }
                Spacer(Modifier.width(Dimens.md))
                Column(Modifier.weight(1f).padding(vertical = Dimens.xs)) {
                    AppText(item.song.title, AppTheme.type.bodyStrong)
                    AppText(
                        status,
                        AppTheme.type.caption,
                        color = if (failed) colors.error else colors.textSecondary,
                    )
                }
                if (failed) {
                    IconAction(
                        icon = R.drawable.ic_download,
                        description = stringResource(R.string.menu_retry_download),
                        onClick = { actions.downloadSong(item.song) },
                        tint = colors.accent,
                    )
                }
                IconAction(
                    icon = R.drawable.ic_close,
                    description = stringResource(R.string.menu_cancel_download),
                    onClick = { actions.cancelDownload(item.videoId) },
                    tint = colors.textSecondary,
                )
            }
        }
        if (items.size > 4) {
            AppText(
                stringResource(R.string.dl_more_count, items.size - 4),
                AppTheme.type.caption,
                color = colors.textSecondary,
                modifier = Modifier.padding(start = Dimens.lg, top = Dimens.xs, bottom = Dimens.sm),
            )
        }
    }
}

@Composable
private fun LibraryContent(
    view: ViewState,
    visible: Visible,
    playback: PlaybackUi,
    liked: Set<Long>,
    songsById: Map<Long, Song>,
    playlists: List<Playlist>,
    downloads: DownloadsUi,
    actions: MusicActions,
    header: @Composable () -> Unit,
    favourites: List<Song>,
    isFavourites: Boolean,
) {
    if (isFavourites) {
        if (favourites.isEmpty()) {
            Column(Modifier.fillMaxSize()) {
                header()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    EmptyState(
                        title = stringResource(R.string.liked_empty_title),
                        body = stringResource(R.string.liked_empty_body),
                    )
                }
            }
        } else {
            SongList(favourites, view.sort, playback, liked, songsById, playlists, actions, header)
        }
        return
    }
    if (visible.totalSongs == 0) {
        Column(Modifier.fillMaxSize()) {
            header()
            // Something is still downloading: the list above says so; no "nothing here" yet.
            if (downloads.active.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    EmptyState(
                        title = stringResource(R.string.dl_empty_title),
                        body = stringResource(R.string.dl_empty_body),
                        actionLabel = stringResource(R.string.dl_empty_action),
                        onAction = { actions.setDestination(Destination.Search) },
                    )
                }
            }
        }
        return
    }
    SongList(
        visible.songs, view.sort, playback, liked, songsById, playlists, actions, header,
    )
}

// ---- Songs ----

private sealed interface Entry {
    val key: String

    class Item(val song: Song, val index: Int) : Entry {
        override val key: String = "s${song.id}"
    }
}

@Composable
private fun SongList(
    songs: List<Song>,
    sort: SortOrder,
    playback: PlaybackUi,
    liked: Set<Long>,
    songsById: Map<Long, Song>,
    playlists: List<Playlist>,
    actions: MusicActions,
    header: @Composable () -> Unit,
) {
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    var playlistPicker by remember { mutableStateOf(false) }
    var newPlaylistDialog by remember { mutableStateOf(false) }
    val selectedSongs = remember(songs, selection) { songs.filter { it.id in selection } }

    val entries = remember(songs) {
        songs.mapIndexed { index, song -> Entry.Item(song, index) }
    }
    val listState = rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = Dimens.xl + LocalBottomInset.current),
        ) {
            item(key = "page_header") { header() }
            item(key = "actions") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.screenEdge, vertical = Dimens.sm),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradientButton(
                        text = stringResource(R.string.button_shuffle),
                        icon = R.drawable.ic_shuffle,
                        onClick = { actions.playCollection(songs, true) },
                        description = stringResource(R.string.cd_play_all),
                    )
                    TonalButton(
                        text = stringResource(R.string.button_play),
                        icon = R.drawable.ic_play,
                        onClick = { actions.playCollection(songs, false) },
                    )
                    Spacer(Modifier.weight(1f))
                    AppText(
                        text = songCountText(songs.size),
                        style = AppTheme.type.bodySmall,
                        color = AppTheme.colors.textSecondary,
                    )
                }
            }
            items(entries, key = { it.key }) { entry ->
                val song = entry.song
                val selected = song.id in selection
                val colors = AppTheme.colors
                val corner = AppTheme.corners.large
                val isFirst = entry.index == 0
                val isLast = entry.index == entries.lastIndex
                val rowShape = RoundedCornerShape(
                    topStart = if (isFirst) corner else 0.dp,
                    topEnd = if (isFirst) corner else 0.dp,
                    bottomStart = if (isLast) corner else 0.dp,
                    bottomEnd = if (isLast) corner else 0.dp,
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.screenEdge)
                        .clip(rowShape)
                        .background(colors.surface)
                        .border(Dimens.hairline, colors.divider, rowShape),
                ) {
                    SongRow(
                        song = song,
                        subtitle = if (song.format.isBlank()) song.artist else stringResource(R.string.song_subtitle_dl, song.artist, song.format),
                        current = song.id.toString() == playback.mediaId,
                        playing = playback.isPlaying,
                        onClick = {
                            if (selection.isEmpty()) actions.playSongs(songs, entry.index)
                            else selection = selection.toggleId(song.id)
                        },
                        onPlayNow = { actions.playSongs(songs, entry.index) },
                        onPlayNext = { actions.playNext(song) },
                        onAddToQueue = { actions.addToQueue(song) },
                        onRadio = { actions.openRadio(song) },
                        favorite = song.id in liked,
                        onToggleFavorite = { actions.toggleLike(song.id) },
                        onOpenDetails = { actions.openSongDetails(song) },
                        selected = selected,
                        onLongPress = { selection = selection.toggleId(song.id) },
                    )
                }
            }
        }
        // Alphabet fast-scroller removed so Downloads stays clean without A, B, C letters on the side.
        // F-100: the multi-selection action bar, only while something is selected.
        if (selection.isNotEmpty()) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenEdge, vertical = Dimens.sm)
                    .navigationBarsPadding(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            AppTheme.colors.surfaceRaised,
                            RoundedCornerShape(Dimens.radiusMedium),
                        )
                        .padding(horizontal = Dimens.xs, vertical = Dimens.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconAction(
                        icon = R.drawable.ic_close,
                        description = stringResource(R.string.sel_cancel),
                        onClick = { selection = emptySet() },
                        tint = AppTheme.colors.textSecondary,
                    )
                    Spacer(Modifier.width(Dimens.sm))
                    AppText(
                        text = stringResource(R.string.sel_count, selection.size),
                        style = AppTheme.type.label,
                        modifier = Modifier.weight(1f),
                    )
                    IconAction(
                        icon = R.drawable.ic_queue,
                        description = stringResource(R.string.sel_add_queue, selection.size),
                        onClick = {
                            actions.addToQueueAll(selectedSongs)
                            selection = emptySet()
                        },
                        tint = AppTheme.colors.textPrimary,
                    )
                    IconAction(
                        icon = R.drawable.ic_favorite,
                        description = stringResource(R.string.sel_like, selection.size),
                        onClick = {
                            actions.likeSeveral(selectedSongs)
                            selection = emptySet()
                        },
                        tint = AppTheme.colors.accent,
                    )
                    IconAction(
                        icon = R.drawable.ic_music_note,
                        description = stringResource(R.string.sel_playlist, selection.size),
                        onClick = { playlistPicker = true },
                        tint = AppTheme.colors.textPrimary,
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.xs, start = Dimens.xs, end = Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.sel_hint),
                        style = AppTheme.type.caption,
                        color = AppTheme.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { selection = songs.map { it.id }.toSet() },
                    ) {
                        AppText(stringResource(R.string.sel_select_all), AppTheme.type.label)
                    }
                }
            }
        }
    }
    if (playlistPicker) {
        com.noob.music.ui.components.GlassDialog(
            title = stringResource(R.string.sel_playlist, selection.size),
            onDismiss = { playlistPicker = false },
        ) {
            val colors = AppTheme.colors
            val ink = colors.textPrimary
            if (playlists.isEmpty()) {
                AppText(stringResource(R.string.pl_empty), AppTheme.type.bodySmall, color = ink.copy(alpha = 0.7f))
            } else {
                playlists.forEach { playlist ->
                    com.noob.music.ui.components.DialogPillButton(
                        text = playlist.name,
                        fill = ink.copy(alpha = 0.10f),
                        textColor = ink,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            actions.appendToPlaylist(playlist.name, selectedSongs)
                            playlistPicker = false
                            selection = emptySet()
                        },
                    )
                }
            }
            com.noob.music.ui.components.DialogPillButton(
                text = stringResource(R.string.pl_new_title),
                fill = colors.accent.copy(alpha = 0.85f),
                textColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    playlistPicker = false
                    newPlaylistDialog = true
                },
            )
        }
    }
    if (newPlaylistDialog) {
        PlaylistNameDialog(
            onDismiss = { newPlaylistDialog = false },
            onSave = { name ->
                newPlaylistDialog = false
                actions.createPlaylist(name, selectedSongs)
                selection = emptySet()
            },
        )
    }
}

/** Small helper: add/remove one id from the selection set. */
private fun Set<Long>.toggleId(id: Long): Set<Long> =
    if (id in this) this - id else this + id

// ---- Artists ----

@Composable
private fun ArtistList(visible: Visible, actions: MusicActions, header: @Composable () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.xl + LocalBottomInset.current),
    ) {
        item(key = "page_header") { header() }
        items(visible.artists, key = { it.key }) { artist ->
            ArtistRow(artist = artist, onClick = { actions.openArtist(artist.key) })
        }
    }
}
