package com.radioactive11.rezo.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.SongResult
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.LoadingState
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

// A playlist page's own sheets (handoff 25b): a song's options (⋮ on a row), the playlist's options
// (⋮ in the top bar), Add to another playlist, Search songs to add, and Delete's confirmation.

// The art, title and a line under it, over an options sheet's rows.
@Composable
private fun OptionsHeader(title: String, subtitle: String, art: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.s8, end = Spacing.s8, bottom = Spacing.s5),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Box(Modifier.size(44.dp)) { art() }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    HorizontalDivider(Modifier.padding(bottom = Spacing.s2))
}

/**
 * ⋮ on a song: Play next, Add to queue, Add to another playlist, Like or Unlike, Go to album, Go to
 * artist, and Remove from this playlist (not in Liked songs, where Unlike takes it out). Each
 * action closes the sheet.
 */
@Composable
fun SongOptionsSheet(
    song: com.radioactive11.rezo.data.model.PlaylistSong,
    subtitle: String,
    liked: Boolean,
    canRemove: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleLike: () -> Unit,
    onGoToAlbum: (() -> Unit)?,
    onGoToArtist: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    RezoSheet(onDismiss = onDismiss) { close ->
        fun then(action: () -> Unit): () -> Unit = {
            action()
            close()
        }
        OptionsHeader(song.name, subtitle) { Artwork(song.image, null, Modifier.size(44.dp)) }
        SheetAction(R.drawable.ic_playlist_play, stringResource(R.string.playlist_play_next), then(onPlayNext))
        SheetAction(R.drawable.ic_playlist_add, stringResource(R.string.playlist_add_to_queue), then(onAddToQueue))
        // Swaps this sheet for the playlist list, so it doesn't close first.
        SheetAction(R.drawable.ic_add_box, stringResource(R.string.playlist_add_to_another), onAddToPlaylist)
        SheetAction(
            if (liked) R.drawable.ic_heart_broken else R.drawable.ic_favorite,
            stringResource(if (liked) R.string.playlist_unlike else R.string.playlist_like),
            then(onToggleLike),
        )
        onGoToAlbum?.let { SheetAction(R.drawable.ic_album, stringResource(R.string.playlist_go_to_album), then(it)) }
        onGoToArtist?.let { SheetAction(R.drawable.ic_person, stringResource(R.string.playlist_go_to_artist), then(it)) }
        if (canRemove) {
            SheetAction(R.drawable.ic_do_not_disturb_on, stringResource(R.string.playlist_remove_from_this), then(onRemove), destructive = true)
        }
    }
}

/**
 * ⋮ in the top bar: Edit playlist, Invite collaborators (yours), Share (the invite link, while it's
 * on), then Delete playlist (yours) or Leave playlist (someone else's).
 */
@Composable
fun PlaylistOptionsSheet(
    title: String,
    stats: String,
    covers: List<String>,
    mine: Boolean,
    canShare: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onInvite: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onLeave: () -> Unit,
) {
    RezoSheet(onDismiss = onDismiss) { close ->
        fun then(action: () -> Unit): () -> Unit = {
            action()
            close()
        }
        OptionsHeader(title, stats) { PlaylistMosaic(covers, Modifier.size(44.dp), radius = Radius.md) }
        SheetAction(R.drawable.ic_edit, stringResource(R.string.playlist_edit), then(onEdit))
        if (mine) SheetAction(R.drawable.ic_person_add, stringResource(R.string.playlist_invite), onInvite)
        if (canShare) SheetAction(R.drawable.ic_share, stringResource(R.string.playlist_share), then(onShare))
        if (mine) {
            SheetAction(R.drawable.ic_delete, stringResource(R.string.playlist_delete), then(onDelete), destructive = true)
        } else {
            SheetAction(R.drawable.ic_logout, stringResource(R.string.playlist_leave), then(onLeave), destructive = true)
        }
    }
}

// "Delete “Late nights”?", and a warning when other people are in it.
@Composable
fun DeletePlaylistDialog(title: String, shared: Boolean, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.playlist_delete_title, title)) },
        text = if (shared) {
            { Text(stringResource(R.string.playlist_delete_everyone)) }
        } else {
            null
        },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.playlist_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_cancel)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

// MARK: - Add to another playlist

/**
 * Add [track] to another playlist, wired to the library: your playlists and the ones you joined
 * (not [excluding], the one it's being added from), ticked where it already is.
 */
@Composable
fun AddToPlaylistSheetHost(track: Track, excluding: String, onDismiss: () -> Unit) {
    val library = AppGraph.library
    val state by library.state.collectAsStateWithLifecycle()
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var contains by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var adding by remember { mutableStateOf<String?>(null) }
    val resources = LocalResources.current
    LaunchedEffect(track.id) { contains = library.playlistsContaining(track.id) }

    AddToPlaylistSheet(
        playlists = state.addablePlaylists.filter { it.id != excluding },
        contains = contains,
        adding = adding,
        onDismiss = onDismiss,
        onPick = { playlist, close ->
            if (contains[playlist.id] == true) {
                toaster.show(resources.getString(R.string.engine_already_in, playlist.title))
            } else if (adding == null) {
                adding = playlist.id
                scope.launch {
                    val done = library.addToPlaylist(listOf(track), playlist)
                    adding = null
                    if (done) close()
                }
            }
        },
    )
}

// [onNewPlaylist] (from a long-press menu) puts "New playlist…" above the list.
@Composable
fun AddToPlaylistSheet(
    playlists: List<Playlist>,
    contains: Map<String, Boolean>,
    adding: String?,
    onDismiss: () -> Unit,
    onPick: (Playlist, close: () -> Unit) -> Unit,
    onNewPlaylist: (() -> Unit)? = null,
) {
    val resources = LocalResources.current
    RezoSheet(onDismiss = onDismiss) { close ->
        SheetTitle(stringResource(R.string.playlist_add_to_title))
        if (onNewPlaylist != null) {
            SheetAction(R.drawable.ic_add, stringResource(R.string.menu_new_playlist), onClick = onNewPlaylist, enabled = adding == null)
        }
        if (playlists.isEmpty()) {
            Text(
                stringResource(R.string.playlist_add_to_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(Spacing.s9),
            )
        } else {
            LazyColumn {
                items(playlists, key = { it.id }) { playlist ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = Spacing.screenEdge),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrackRowLike(
                            title = playlist.title,
                            subtitle = resources.songCount(playlist.trackCount),
                            covers = playlist.coverImages,
                            enabled = adding == null,
                            onClick = { onPick(playlist, close) },
                            modifier = Modifier.weight(1f),
                        )
                        when {
                            adding == playlist.id -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            contains[playlist.id] == true -> Icon(
                                painterResource(R.drawable.ic_check),
                                stringResource(R.string.playlist_already_in_it),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

// A playlist in a list: its mosaic, name and song count.
@Composable
private fun TrackRowLike(
    title: String,
    subtitle: String,
    covers: List<String>,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Spacing.screenEdge, vertical = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        PlaylistMosaic(covers, Modifier.size(Sizes.rowArtwork), radius = Radius.md)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// MARK: - Search songs to add

/** Search songs to add (from an empty playlist): results as you type, each added with ⊕. */
@Composable
fun AddSongsSheet(
    state: AddSongsState,
    inPlaylist: Set<String>,
    playlistName: String,
    onQuery: (String) -> Unit,
    onAdd: (SongResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val inPreview = LocalInspectionMode.current
    val haptics = rememberHaptics()
    RezoSheet(onDismiss = onDismiss) { _ ->
        SheetTitle(stringResource(R.string.playlist_add_songs_title))
        CompactSearchField(
            value = state.query,
            onValueChange = onQuery,
            placeholder = stringResource(R.string.playlist_search_to_add),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s6).focusRequester(focus),
        )
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight().imePadding().padding(top = Spacing.s4)) {
            val typed = state.query.isNotBlank()
            if (state.searching && state.results.isEmpty()) {
                item { LoadingState() }
            } else if (typed && !state.searching && state.results.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.playlist_no_songs_found, state.query),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(Spacing.s9),
                    )
                }
            }
            items(state.results, key = { it.amId }) { result ->
                val added = result.amId in inPlaylist
                // Tapping the row adds it too, like its ⊕.
                TrackRow(
                    title = result.name,
                    subtitle = result.artistName,
                    onClick = {
                        if (!added) {
                            haptics.tap()
                            onAdd(result)
                        }
                    },
                    artworkUrl = result.image,
                    trailing = {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onAdd(result)
                            },
                            enabled = !added,
                        ) {
                            Icon(
                                painterResource(if (added) R.drawable.ic_check else R.drawable.ic_add_circle),
                                contentDescription = stringResource(
                                    if (added) R.string.playlist_song_is_in else R.string.playlist_add_song_to,
                                    result.name,
                                    playlistName,
                                ),
                                tint = if (added) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    },
                )
            }
        }
    }
    LaunchedEffect(Unit) { if (!inPreview) focus.requestFocus() }
}
