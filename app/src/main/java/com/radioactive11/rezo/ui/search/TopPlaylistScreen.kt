package com.radioactive11.rezo.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.TopPlaylist
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.TrendingSong
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.library.PlaylistBackdrop
import com.radioactive11.rezo.ui.library.PlaylistLoading
import com.radioactive11.rezo.ui.library.PlaylistMessage
import com.radioactive11.rezo.ui.library.PlaylistPlayButtons
import com.radioactive11.rezo.ui.library.RezoSheet
import com.radioactive11.rezo.ui.library.playlistHeaderTop
import com.radioactive11.rezo.ui.library.playlistStats
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * One of Apple's top playlists, opened from Explore's big cards (rezo-web's PhoneTopPlaylist):
 * read-only, in the playlist page's layout. Its cover over a blur of itself, the title, the
 * curator with the song count and length, and the description (tap it for all of it); then Play /
 * Shuffle and the songs, each with its heart (when liked) and ⋮ menu. Pull down to refresh.
 *
 * [name] shows before it loads.
 */
@Composable
fun TopPlaylistScreen(id: String, name: String?, modifier: Modifier = Modifier) {
    val model: TopPlaylistViewModel = viewModel { TopPlaylistViewModel(id) }
    val state by model.state.collectAsStateWithLifecycle()
    val player = AppGraph.player
    val playerState by player.state.collectAsStateWithLifecycle()
    val queue by player.queue.collectAsStateWithLifecycle()
    val liked by AppGraph.likes.liked.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()

    val title = state.playlist?.name ?: name.orEmpty()
    val fromHere = state.songs.any { it.id == playerState.track?.id }

    TopPlaylistContent(
        state = state,
        title = title,
        nowPlayingId = playerState.track?.id,
        isPlaying = playerState.isPlaying,
        shuffleOn = fromHere && queue.shuffle,
        liked = liked,
        actions = TopPlaylistActions(
            onBack = { navigator.back() },
            onRetry = { model.load() },
            onRefresh = { model.load(again = true) },
            // Play pauses and resumes while a song from here is on.
            onPlay = {
                haptics.tap()
                if (fromHere) player.toggle() else if (state.songs.isNotEmpty()) player.play(state.songs, 0, title)
            },
            onShuffle = {
                haptics.tap()
                if (state.songs.isNotEmpty()) player.startList(state.songs, shuffled = true, from = title)
            },
            onPlaySong = { index ->
                haptics.tap()
                player.play(state.songs, index, title)
            },
            onUnlike = { track ->
                haptics.select()
                scope.launch { AppGraph.likes.set(track, false) }
            },
            onSongMenu = { menus.open(MenuSubject.Song(it)) },
        ),
        modifier = modifier,
    )
}

// Everything a top playlist's page can be asked to do. Previews and screenshots leave them empty.
class TopPlaylistActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlaySong: (index: Int) -> Unit = {},
    val onUnlike: (Track) -> Unit = {},
    // A song's menu, from its ⋮ or a long press (null in previews: no menus).
    val onSongMenu: ((Track) -> Unit)? = null,
)

/**
 * Draws a top playlist's page from [state]. [title] is its name, or the one it was opened with
 * while it loads. [nowPlayingId] / [isPlaying] mark the song that's on; [liked] is every liked
 * song's id (the hearts).
 */
@Composable
fun TopPlaylistContent(
    state: TopPlaylistState,
    title: String,
    nowPlayingId: String?,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    liked: Set<String>,
    actions: TopPlaylistActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val playlist = state.playlist
        when {
            // Gone from the charts: back to Explore, which shows the top playlists now.
            state.phase == TopPlaylistPhase.MISSING -> PlaylistMessage(title, actions.onBack) {
                EmptyState(
                    title = stringResource(R.string.search_top_playlist_gone),
                    message = stringResource(R.string.search_top_playlist_gone_message),
                    icon = R.drawable.ic_library_music,
                    actionLabel = stringResource(R.string.search_top_playlist_see_top),
                    onAction = actions.onBack,
                )
            }
            state.phase == TopPlaylistPhase.FAILED -> PlaylistMessage(title, actions.onBack) {
                ErrorState(title = stringResource(R.string.search_top_playlist_failed), onRetry = actions.onRetry)
            }
            playlist == null -> PlaylistLoading(title, actions.onBack)
            else -> TopPlaylistPage(state, playlist, nowPlayingId, isPlaying, shuffleOn, liked, actions)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopPlaylistPage(
    state: TopPlaylistState,
    playlist: TopPlaylist,
    nowPlayingId: String?,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    liked: Set<String>,
    actions: TopPlaylistActions,
) {
    val list = rememberLazyListState()
    val density = LocalDensity.current
    // Past the header's title, the name shows in the top bar.
    val pastHeader by remember {
        derivedStateOf {
            list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > with(density) { 280.dp.toPx() }
        }
    }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val songs = state.songs
    val fromHere = songs.any { it.id == nowPlayingId }
    val playLabel = if (fromHere && isPlaying) stringResource(R.string.components_pause) else stringResource(R.string.playlist_play_spoken, playlist.name)
    val top = playlistHeaderTop()

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = actions.onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = Spacing.s12), modifier = Modifier.fillMaxSize()) {
            item(key = "header") { TopPlaylistHeader(state, playlist, top, onAbout = { aboutOpen = true }) }
            item(key = "play") {
                PlaylistPlayButtons(
                    onPlay = actions.onPlay,
                    onShuffle = actions.onShuffle,
                    isPlaying = fromHere && isPlaying,
                    shuffleOn = shuffleOn,
                    enabled = songs.isNotEmpty(),
                    playLabel = playLabel,
                    modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
                )
            }
            if (songs.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.search_top_playlist_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = 30.dp),
                    )
                }
            } else {
                // Keyed by place as well as id: a chart can list a song twice.
                itemsIndexed(songs, key = { index, track -> "song:$index:${track.id}" }) { index, track ->
                    TopPlaylistSongRow(
                        track = track,
                        isCurrent = track.id == nowPlayingId,
                        isPlaying = isPlaying,
                        liked = track.id in liked,
                        divider = index < songs.lastIndex,
                        onPlay = { actions.onPlaySong(index) },
                        onUnlike = { actions.onUnlike(track) },
                        onMenu = actions.onSongMenu?.let { open -> { open(track) } },
                    )
                }
            }
        }
    }

    DetailTopBar(title = playlist.name, onBack = actions.onBack, solid = pastHeader)

    val description = playlist.description?.takeIf { it.isNotBlank() }
    if (aboutOpen && description != null) {
        AboutSheet(name = playlist.name, description = description, onDismiss = { aboutOpen = false })
    }
}

// The backdrop, the cover, the title, "Apple Music · 49 songs · 2 hr 29 min" and the description.
@Composable
private fun TopPlaylistHeader(state: TopPlaylistState, playlist: TopPlaylist, top: Dp, onAbout: () -> Unit) {
    val resources = LocalResources.current
    val bigText = LocalDensity.current.fontScale >= 1.5f
    val coverSize = if (bigText) 180.dp else 240.dp
    val shape = RoundedCornerShape(Radius.tile)
    val stats = resources.playlistStats(state.songs.size, state.totalMillis, songsLoaded = true)
    val curator = playlist.curatorName?.takeIf { it.isNotBlank() }
    Box(Modifier.fillMaxWidth()) {
        // 540dp tall whatever the header's height, behind the buttons below too.
        PlaylistBackdrop(
            cover = playlist.image,
            modifier = Modifier
                .matchParentSize()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(540.dp),
        )
        Column(
            Modifier.fillMaxWidth().padding(top = top, start = Spacing.s8, end = Spacing.s8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Artwork(
                url = playlist.image,
                contentDescription = null,
                shape = shape,
                fallbackIcon = R.drawable.ic_library_music,
                modifier = Modifier
                    .size(coverSize)
                    .shadow(30.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clearAndSetSemantics { },
            )

            Text(
                text = playlist.name,
                style = MaterialTheme.typography.headlineMedium.copy(lineHeight = MaterialTheme.typography.headlineMedium.fontSize * 1.1f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.s7).semantics { heading() },
            )

            Text(
                text = buildAnnotatedString {
                    if (curator != null) {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) { append(curator) }
                        append(" · ")
                    }
                    append(stats)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.s3),
            )

            playlist.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.gray300,
                    textAlign = TextAlign.Center,
                    maxLines = if (bigText) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .clickable(onClickLabel = stringResource(R.string.search_top_playlist_about, playlist.name), onClick = onAbout),
                )
            }
        }
    }
}

// A song: its cover (with moving bars while it plays), the title over the artist, a heart if you've
// liked it (tap to unlike) and ⋮ for its menu. Tapping the row plays it; a long press opens the menu.
@Composable
private fun TopPlaylistSongRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    liked: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    onUnlike: () -> Unit,
    onMenu: (() -> Unit)?,
) {
    TrackRow(
        title = track.title,
        subtitle = track.artist,
        onClick = onPlay,
        artworkUrl = track.image,
        isCurrent = isCurrent,
        isPlaying = isPlaying,
        showDivider = divider,
        onLongClick = onMenu,
        trailing = {
            if (liked) {
                IconButton(onClick = onUnlike) {
                    Icon(
                        painterResource(R.drawable.ic_favorite_filled),
                        stringResource(R.string.playlist_unlike),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (onMenu != null) {
                MoreButton(onClick = onMenu, contentDescription = stringResource(R.string.playlist_song_options, track.title))
            }
        },
    )
}

// All of the description, from tapping it.
@Composable
private fun AboutSheet(name: String, description: String, onDismiss: () -> Unit) {
    RezoSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = Spacing.screenEdge)
                .padding(top = Spacing.s1, bottom = Spacing.s4)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.gray300,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Preview(heightDp = 1200)
@Composable
private fun TopPlaylistPreview() {
    val songs = List(6) { i ->
        TrendingSong(amId = "s$i", name = "Song ${i + 1}", artistName = "Nova Reyes", image = "https://example.com/$i.jpg", durationMs = 200_000)
    }
    val playlist = TopPlaylist(
        amId = "pl.1",
        name = "Today’s Hits",
        curatorName = "Apple Music",
        description = "The biggest songs in the world right now, updated every Friday.",
        image = "https://example.com/cover.jpg",
        tracks = songs,
    )
    PreviewSurface {
        TopPlaylistContent(
            state = TopPlaylistState(TopPlaylistPhase.LOADED, playlist, songs.map { it.toTrack() }),
            title = playlist.name,
            nowPlayingId = "s1",
            isPlaying = true,
            shuffleOn = false,
            liked = setOf("s2"),
            actions = TopPlaylistActions(),
        )
    }
}
