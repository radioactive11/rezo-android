package com.radioactive11.rezo.ui.library

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.PlaylistSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.TrackListSkeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * A playlist's page (iOS Playlist handoff 25b "Mosaic"), Liked songs too: a 2×2 of the first four
 * covers over a blur of the first, the title, who made it, the song count and length, and the
 * description; then Play / Shuffle, search and sort, the songs and Recommended. Edit (the ⋮ menu)
 * renames it and reorders or removes songs. The name fades into the top bar once the header has
 * scrolled away. Pull down to refresh.
 *
 * [name] shows before it loads; [startEditing] opens it ready to edit (a menu's "Edit playlist",
 * or a playlist just made). Not here until rezo-srv has them: public playlists, listen-only roles
 * and downloads.
 */
@Composable
fun PlaylistScreen(id: String, name: String?, startEditing: Boolean, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as Application
    val model: PlaylistViewModel = viewModel { PlaylistViewModel(app, id, name, startEditing) }
    val state by model.state.collectAsStateWithLifecycle()
    val addSongs by model.addSongs.collectAsStateWithLifecycle()
    val player = AppGraph.player
    val playerState by player.state.collectAsStateWithLifecycle()
    val queue by player.queue.collectAsStateWithLifecycle()
    val liked by AppGraph.likes.liked.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    var sheet by remember { mutableStateOf<PlaylistSheet?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }

    // Back while editing finishes editing (saving, as Done does), rather than leaving the page.
    BackHandler(enabled = state.editing) { model.finishEditing() }

    val tracks = { state.view.map { it.track } }
    val fromHere = state.songs.any { it.amId == playerState.track?.id }

    PlaylistContent(
        state = state,
        nowPlayingId = playerState.track?.id,
        isPlaying = playerState.isPlaying,
        shuffleOn = fromHere && queue.shuffle,
        liked = liked,
        actions = PlaylistActions(
            onBack = { if (state.editing) model.finishEditing() else navigator.back() },
            onRetry = model::load,
            onRefresh = model::refresh,
            onPlay = {
                haptics.tap()
                if (fromHere) player.toggle() else if (state.view.isNotEmpty()) player.play(tracks(), 0, state.title)
            },
            onShuffle = {
                haptics.tap()
                if (state.view.isNotEmpty()) player.startList(tracks(), shuffled = true, from = state.title)
            },
            onPlaySong = { index ->
                haptics.tap()
                player.play(tracks(), index, state.title)
            },
            onUnlike = { song ->
                haptics.select()
                if (state.isLiked) model.remove(song) else scope.launch { AppGraph.likes.set(song.track, false) }
            },
            onSongOptions = { sheet = PlaylistSheet.Song(it) },
            // The song's menu, as everywhere (⋮ also has Remove from this playlist).
            onSongLongClick = { menus.open(MenuSubject.Song(it.track)) },
            onSuggestionLongClick = { menus.open(MenuSubject.Song(it)) },
            onQuery = model::setQuery,
            onSort = model::setSort,
            onSearchToAdd = { sheet = PlaylistSheet.Search },
            onRefreshSuggestions = {
                haptics.tap()
                model.refreshSuggestions()
            },
            onAddSuggestion = model::add,
            onPlaySuggestion = { player.play(listOf(it), 0, resources.getString(R.string.playlist_from_recommended)) },
            onInvite = { sheet = PlaylistSheet.Invite },
            onOptions = { sheet = PlaylistSheet.Options },
            onDone = model::finishEditing,
            onDraft = model::editDraft,
            onRemove = model::remove,
            onDragStart = model::dragStarted,
            onDragMove = model::dragMove,
            onDragEnd = model::dragEnded,
            onMoveBy = model::moveBy,
        ),
        modifier = modifier,
    )

    val playlist = state.playlist
    when (val open = sheet) {
        is PlaylistSheet.Song -> {
            val song = open.song
            val track = song.track
            val songLiked = song.amId in liked
            SongOptionsSheet(
                song = song,
                // "Okomi · added by Priya" in a shared playlist.
                subtitle = song.addedBy?.takeIf { state.isShared }?.let { adder ->
                    resources.getString(R.string.playlist_joined, song.artistName, resources.getString(R.string.playlist_added_by, resources.personName(adder)))
                } ?: song.artistName,
                liked = songLiked,
                canRemove = !state.isLiked,
                onDismiss = { sheet = null },
                onPlayNext = { player.playNext(track) },
                onAddToQueue = { player.addToQueue(track) },
                onAddToPlaylist = { sheet = PlaylistSheet.AddTo(track) },
                onToggleLike = {
                    if (songLiked && state.isLiked) model.remove(song) else scope.launch { AppGraph.likes.set(track, !songLiked) }
                },
                onGoToAlbum = track.albumId?.let { albumId -> { navigator.open(Route.Album(albumId, track.album)) } },
                onGoToArtist = track.artistId?.let { artistId -> { navigator.open(Route.Artist(artistId, track.artist)) } },
                onRemove = { model.remove(song) },
            )
        }
        PlaylistSheet.Options -> if (playlist != null) {
            PlaylistOptionsSheet(
                title = state.title,
                stats = resources.playlistStats(state.songCount, state.totalMillis, state.songsLoaded),
                covers = state.covers,
                mine = playlist.isMine,
                canShare = playlist.inviteUrl != null,
                onDismiss = { sheet = null },
                onEdit = model::startEditing,
                onInvite = { sheet = PlaylistSheet.Invite },
                onShare = {
                    playlist.inviteUrl?.let { context.shareText(it, resources.getString(R.string.library_share_subject, playlist.title)) }
                },
                onDelete = { confirmingDelete = true },
                onLeave = {
                    AppGraph.library.remove(playlist)
                    navigator.back()
                },
            )
        }
        PlaylistSheet.Invite -> InviteSheetHost(playlistId = state.playlist?.id ?: "", onDismiss = { sheet = null })
        is PlaylistSheet.AddTo -> AddToPlaylistSheetHost(track = open.track, excluding = state.playlist?.id ?: "", onDismiss = { sheet = null })
        PlaylistSheet.Search -> AddSongsSheet(
            state = addSongs,
            inPlaylist = state.songs.map { it.amId }.toSet(),
            playlistName = state.title,
            onQuery = model::searchToAdd,
            onAdd = { model.add(it.toTrack()) },
            onDismiss = {
                sheet = null
                model.clearSearchToAdd()
            },
        )
        null -> Unit
    }

    if (confirmingDelete && playlist != null) {
        DeletePlaylistDialog(
            title = state.title,
            shared = playlist.memberCount > 0,
            onDelete = {
                confirmingDelete = false
                AppGraph.library.remove(playlist)
                navigator.back()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

// The sheets a playlist's page opens.
private sealed interface PlaylistSheet {
    data class Song(val song: PlaylistSong) : PlaylistSheet
    data object Options : PlaylistSheet
    data object Invite : PlaylistSheet
    data class AddTo(val track: Track) : PlaylistSheet
    data object Search : PlaylistSheet
}

// Everything a playlist's page can be asked to do. Previews and screenshots leave them empty.
class PlaylistActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlaySong: (index: Int) -> Unit = {},
    val onUnlike: (PlaylistSong) -> Unit = {},
    val onSongOptions: (PlaylistSong) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSort: (PlaylistSort) -> Unit = {},
    val onSearchToAdd: () -> Unit = {},
    val onRefreshSuggestions: () -> Unit = {},
    val onAddSuggestion: (Track) -> Unit = {},
    val onPlaySuggestion: (Track) -> Unit = {},
    val onInvite: () -> Unit = {},
    val onOptions: () -> Unit = {},
    // Edit mode.
    val onDone: () -> Unit = {},
    val onDraft: (PlaylistDraft) -> Unit = {},
    val onRemove: (PlaylistSong) -> Unit = {},
    val onDragStart: () -> Unit = {},
    val onDragMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    val onDragEnd: (amId: String) -> Unit = {},
    val onMoveBy: (PlaylistSong, delta: Int) -> Unit = { _, _ -> },
    // A song's long-press menu, in the list or in Recommended (null in previews).
    val onSongLongClick: ((PlaylistSong) -> Unit)? = null,
    val onSuggestionLongClick: ((Track) -> Unit)? = null,
)

// The header's top: below the status bar and the top bar, with a little room. Top playlists' pages
// (ui/search) share it, and the loading and message states below.
@Composable
internal fun playlistHeaderTop(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp + Spacing.s4

/**
 * Draws a playlist's page from [state]: the page, or edit mode. [nowPlayingId] / [isPlaying] mark
 * the song that's on; [liked] is every liked song's id (the hearts).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistContent(
    state: PlaylistUiState,
    nowPlayingId: String?,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    liked: Set<String>,
    actions: PlaylistActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            state.phase == PlaylistPhase.MISSING -> PlaylistMessage(state.title, actions.onBack) {
                EmptyState(
                    title = stringResource(R.string.playlist_missing),
                    message = stringResource(R.string.playlist_missing_message),
                    icon = R.drawable.ic_library_music,
                )
            }
            state.phase == PlaylistPhase.FAILED -> PlaylistMessage(state.title, actions.onBack) {
                ErrorState(title = stringResource(R.string.playlist_failed), onRetry = actions.onRetry)
            }
            state.playlist == null -> PlaylistLoading(state.title, actions.onBack)
            state.editing -> PlaylistEditor(state, actions)
            else -> PlaylistPage(state, nowPlayingId, isPlaying, shuffleOn, liked, actions)
        }
    }
}

// A message in the middle of the page, under a plain top bar.
@Composable
internal fun PlaylistMessage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    DetailTopBar(title = title, onBack = onBack)
}

// Before anything's known: the name it was opened with, over grey shapes.
@Composable
internal fun PlaylistLoading(title: String, onBack: () -> Unit) {
    val label = stringResource(R.string.components_loading)
    Column(
        Modifier.fillMaxSize().padding(top = playlistHeaderTop()).semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Skeleton(Modifier.size(240.dp), RoundedCornerShape(Radius.tile))
        if (title.isNotEmpty()) {
            Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Spacing.s7, start = Spacing.s8, end = Spacing.s8))
        } else {
            Skeleton(Modifier.padding(top = Spacing.s7).width(180.dp).height(24.dp))
        }
        Skeleton(Modifier.padding(top = Spacing.s5).width(120.dp).height(12.dp))
        TrackListSkeleton(Modifier.padding(top = Spacing.s9), rows = 5)
    }
    DetailTopBar(title = title, onBack = onBack, solid = false)
}

// MARK: - The page

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPage(
    state: PlaylistUiState,
    nowPlayingId: String?,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    liked: Set<String>,
    actions: PlaylistActions,
) {
    val list = rememberLazyListState()
    val density = LocalDensity.current
    // Past the header's title, the name shows in the top bar.
    val pastHeader by remember {
        derivedStateOf {
            list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > with(density) { 280.dp.toPx() }
        }
    }
    val resources = LocalResources.current
    val fromHere = state.songs.any { it.amId == nowPlayingId }
    val playLabel = if (fromHere && isPlaying) stringResource(R.string.components_pause) else stringResource(R.string.playlist_play_spoken, state.title)
    val top = playlistHeaderTop()

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = actions.onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = Spacing.s12), modifier = Modifier.fillMaxSize()) {
            item(key = "header") { PlaylistHeader(state, top) }
            item(key = "play") {
                PlaylistPlayButtons(
                    onPlay = actions.onPlay,
                    onShuffle = actions.onShuffle,
                    isPlaying = fromHere && isPlaying,
                    shuffleOn = shuffleOn,
                    enabled = state.view.isNotEmpty(),
                    playLabel = playLabel,
                    modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
                )
            }
            if (state.isEmpty) {
                item(key = "empty") { EmptyPlaylist(actions.onSearchToAdd) }
            } else {
                if (state.songs.isNotEmpty()) {
                    item(key = "tools") {
                        PlaylistTools(
                            query = state.query,
                            onQuery = actions.onQuery,
                            sort = state.sort,
                            sorts = state.sorts,
                            defaultSort = state.defaultSort,
                            onSort = actions.onSort,
                            modifier = Modifier.padding(top = Spacing.s2, bottom = Spacing.s4),
                        )
                    }
                }
                songs(state, nowPlayingId, isPlaying, liked, actions, resources)
            }
            if (!state.isLiked) suggestions(state, actions)
        }
    }

    DetailTopBar(title = state.title, onBack = actions.onBack, solid = pastHeader) { onImage ->
        if (state.isMine && !state.isLiked) {
            BarIconButton(R.drawable.ic_person_add, stringResource(R.string.playlist_invite), actions.onInvite, onImage = onImage)
        }
        if (!state.isLiked) {
            MoreButton(actions.onOptions, contentDescription = stringResource(R.string.playlist_options), onImage = onImage)
        }
    }
}

// The backdrop, the mosaic, the title, who made it, the stats and the description.
@Composable
private fun PlaylistHeader(state: PlaylistUiState, top: Dp) {
    val resources = LocalResources.current
    val bigText = LocalDensity.current.fontScale >= 1.5f
    val mosaic = if (bigText) 180.dp else 240.dp
    val shape = RoundedCornerShape(Radius.tile)
    Box(Modifier.fillMaxWidth()) {
        // 540dp tall whatever the header's height, behind the buttons below too.
        PlaylistBackdrop(
            cover = state.covers.firstOrNull(),
            modifier = Modifier
                .matchParentSize()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(540.dp),
        )
        Column(
            Modifier.fillMaxWidth().padding(top = top, start = Spacing.s8, end = Spacing.s8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val art = Modifier
                .size(mosaic)
                .shadow(30.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clearAndSetSemantics { }
            if (state.isLiked && state.covers.isEmpty()) LikedArt(art, radius = Radius.tile) else PlaylistMosaic(state.covers, art, radius = Radius.tile)

            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineMedium.copy(lineHeight = MaterialTheme.typography.headlineMedium.fontSize * 1.1f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.s7).semantics { heading() },
            )

            if (!state.isLiked && state.people.isNotEmpty()) {
                val names = resources.madeBy(state.people)
                val spoken = stringResource(R.string.playlist_made_by_spoken, names)
                Row(
                    Modifier.padding(top = Spacing.s4).clearAndSetSemantics { contentDescription = spoken },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
                ) {
                    FaceStack(state.people, size = 22.dp, max = 4)
                    Text(names, style = MaterialTheme.typography.bodyLarge, color = Palette.gray200, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Text(
                text = resources.playlistStats(state.songCount, state.totalMillis, state.songsLoaded),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.s2),
            )

            state.playlist?.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.gray300,
                    textAlign = TextAlign.Center,
                    maxLines = if (bigText) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

// The songs, or grey rows while they load, or "No songs match".
private fun LazyListScope.songs(
    state: PlaylistUiState,
    nowPlayingId: String?,
    isPlaying: Boolean,
    liked: Set<String>,
    actions: PlaylistActions,
    resources: android.content.res.Resources,
) {
    when {
        !state.songsLoaded -> item(key = "skeleton") { TrackListSkeleton(rows = state.songCount.coerceIn(4, 8)) }
        state.view.isEmpty() -> item(key = "no-match") {
            Text(
                text = stringResource(R.string.playlist_no_match, state.query),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(30.dp),
            )
        }
        else -> itemsIndexed(state.view, key = { _, song -> "song:${song.amId}" }) { index, song ->
            val adder = song.addedBy?.takeIf { state.isShared }
            PlaylistSongRow(
                song = song,
                subtitle = resources.getString(R.string.playlist_joined, song.artistName, addedWhen(song.added)),
                adder = adder,
                adderName = adder?.let { resources.personName(it) },
                isCurrent = song.amId == nowPlayingId,
                isPlaying = isPlaying,
                liked = song.amId in liked,
                divider = index < state.view.lastIndex,
                onPlay = { actions.onPlaySong(index) },
                onUnlike = { actions.onUnlike(song) },
                onMore = { actions.onSongOptions(song) },
                onLongClick = actions.onSongLongClick?.let { { it(song) } },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

// No songs yet: a way to find some (then Suggested songs follow).
@Composable
private fun EmptyPlaylist(onSearchToAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            stringResource(R.string.playlist_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(Palette.surfaceActive, RoundedCornerShape(Radius.lg))
                .clickable(onClick = onSearchToAdd)
                .padding(horizontal = Spacing.s5),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Icon(painterResource(R.drawable.ic_search), null, tint = Palette.gray400, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.playlist_search_to_add), style = MaterialTheme.typography.bodyLarge, color = Palette.gray400)
        }
    }
}

// Recommended (Suggested songs on an empty playlist): four at a time, each added with a tap.
private fun LazyListScope.suggestions(state: PlaylistUiState, actions: PlaylistActions) {
    if (state.suggestions.isEmpty() && !state.loadingSuggestions) return
    item(key = "recs-header") {
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.screenEdge, end = Spacing.s5, top = 30.dp, bottom = Spacing.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (state.isEmpty) R.string.playlist_suggested else R.string.playlist_recommended),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(if (state.isEmpty) R.string.playlist_suggested_detail else R.string.playlist_recommended_detail),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(
                onClick = actions.onRefreshSuggestions,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Palette.surfaceActive, contentColor = Color.White),
            ) {
                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.playlist_refresh_recommendations))
            }
        }
    }
    if (state.suggestions.isEmpty()) {
        item(key = "recs-loading") { TrackListSkeleton(rows = 4) }
    }
    state.suggestions.take(4).forEach { track ->
        item(key = "rec:${track.id}") {
            SuggestionRow(
                track = track,
                playlistName = state.title,
                canAdd = state.playlist != null,
                onAdd = { actions.onAddSuggestion(track) },
                onPlay = { actions.onPlaySuggestion(track) },
                onLongClick = actions.onSuggestionLongClick?.let { { it(track) } },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

// MARK: - Edit mode

// Name, description and the invite link switch (yours only), then the songs with ⊖ to remove and
// ≡ to drag. Done saves.
@Composable
private fun PlaylistEditor(state: PlaylistUiState, actions: PlaylistActions) {
    val list = rememberLazyListState()
    val songs by rememberUpdatedState(state.songs)
    fun indexOf(key: Any) = songs.indexOfFirst { "song:${it.amId}" == key }
    val reorder = rememberReorderState(
        list = list,
        onMove = { from, to -> actions.onDragMove(indexOf(from), indexOf(to)) },
        onEnd = { key -> (key as? String)?.removePrefix("song:")?.let(actions.onDragEnd) },
        isSong = { (it as? String)?.startsWith("song:") == true },
    )
    val reduceMotion = com.radioactive11.rezo.ui.theme.rememberReduceMotion()

    LazyColumn(
        state = list,
        contentPadding = PaddingValues(top = playlistHeaderTop(), bottom = Spacing.s12),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.isMine) {
            item(key = "panel") { PlaylistEditPanel(state.draft, actions.onDraft) }
        }
        item(key = "hint") { EditHint(state.canReorder, Modifier.padding(top = Spacing.s5, bottom = Spacing.s4)) }
        itemsIndexed(state.songs, key = { _, song -> "song:${song.amId}" }) { index, song ->
            val key = "song:${song.amId}"
            val dragging = reorder.draggingKey == key
            Column(
                Modifier
                    .then(if (dragging || reduceMotion) Modifier else Modifier.animateItem(placementSpec = RowShift))
                    .reorderLift(reorder, key),
            ) {
                EditSongRow(
                    song = song,
                    onRemove = { actions.onRemove(song) },
                    dragHandle = if (state.canReorder) Modifier.dragHandle(reorder, key, actions.onDragStart) else null,
                    onMoveUp = if (state.canReorder && index > 0) {
                        { actions.onMoveBy(song, -1) }
                    } else {
                        null
                    },
                    onMoveDown = if (state.canReorder && index < state.songs.lastIndex) {
                        { actions.onMoveBy(song, 1) }
                    } else {
                        null
                    },
                )
                if (index < state.songs.lastIndex && !dragging) RowDivider(start = 116.dp)
            }
        }
    }

    DetailTopBar(title = state.title, onBack = actions.onBack) {
        TextButton(onClick = actions.onDone) {
            Text(stringResource(R.string.playlist_done), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Preview(heightDp = 900)
@Composable
private fun PlaylistPreview() {
    PreviewSurface {
        PlaylistContent(
            state = PlaylistSamples.loaded,
            nowPlayingId = "s1",
            isPlaying = true,
            shuffleOn = false,
            liked = setOf("s0", "s3"),
            actions = PlaylistActions(),
        )
    }
}
