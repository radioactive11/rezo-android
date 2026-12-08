package com.radioactive11.rezo.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.auth.AppUser
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.RankedSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.AccountButton
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Spacing
import com.radioactive11.rezo.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

/**
 * The Home tab's first page (handoff 01_home_18c "Artist pulse", as the iPhone app's HomeView builds
 * it): Your artists, then Trending as three swipeable cards and a list to #10, then the genre tiles.
 * Tapping an artist swaps Trending for their top songs; tapping them again, or the ✕ chip, goes
 * back. Pull down to refresh.
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val model: HomeViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val player by AppGraph.player.state.collectAsStateWithLifecycle()
    val user by AppGraph.auth.user.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val menus = LocalItemMenus.current

    // Where the songs play from, as the full player says ("Top 100: Global", "Top songs · SZA").
    val selected = state.selectedArtist
    val listName = when {
        selected != null -> stringResource(R.string.home_top_songs_of, selected.title)
        else -> state.chartName ?: stringResource(R.string.home_top_songs)
    }

    HomeContent(
        state = state,
        user = user,
        nowPlayingId = player.track?.id,
        isPlaying = player.isPlaying,
        onSelectArtist = { artist ->
            haptics.select()
            model.select(artist)
        },
        onClearArtist = {
            haptics.select()
            model.clearSelection()
        },
        // Playing a song queues the rest of the list after it. Tapping the song that's on pauses
        // or resumes it.
        onPlay = { songs, index ->
            haptics.tap()
            AppGraph.player.play(songs.map(RankedSong::track), index, from = listName)
        },
        onRetry = model::retry,
        onRefresh = model::refresh,
        onSongLongClick = { menus.open(MenuSubject.Song(it)) },
        // Tapping an artist here filters the songs, so their menu offers Go to artist.
        onArtistLongClick = { menus.open(MenuSubject.Artist(it), opensArtist = true) },
        // In the app's scope: Home goes away as soon as you're signed out.
        onLogOut = { AppGraph.scope.launch { AppGraph.auth.signOut() } },
        modifier = modifier,
    )
}

/**
 * Draws Home from plain [state], for the app, previews and screenshot tests. The top bar holds the
 * account button ([user]). [nowPlayingId] and [isPlaying] mark the song that's on.
 *
 * [onSongLongClick] and [onArtistLongClick] open the long-press menus (handoff 11); while they're
 * null (previews), a long press does nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeState,
    user: AppUser?,
    nowPlayingId: String?,
    isPlaying: Boolean,
    onSelectArtist: (Artist) -> Unit,
    onClearArtist: () -> Unit,
    onPlay: (songs: List<RankedSong>, index: Int) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
    onSongLongClick: ((Track) -> Unit)? = null,
    onArtistLongClick: ((Artist) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val toaster = LocalToaster.current
    val navigator = LocalNavigator.current
    val activitySoon = stringResource(R.string.home_activity_soon)
    val followingSoon = stringResource(R.string.home_following_soon)
    val pickArtistsSoon = stringResource(R.string.home_pick_artists_soon)
    // The bar turns a shade lighter once the page scrolls under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            HomeTopBar(
                user = user,
                onActivity = { toaster.show(activitySoon) },
                onLogOut = onLogOut,
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        // The top bar keeps clear of the status bar itself; the app frame looks after the bottom.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = Spacing.s2, bottom = Spacing.s9),
            ) {
                when (state.phase) {
                    HomePhase.LOADING -> item(key = "loading") { HomeSkeleton() }
                    HomePhase.FAILED -> item(key = "failed") {
                        ErrorState(
                            title = stringResource(R.string.home_failed_title),
                            onRetry = onRetry,
                            modifier = Modifier.padding(top = 96.dp),
                        )
                    }
                    HomePhase.LOADED -> {
                        item(key = "artists") {
                            if (state.artists.isEmpty()) {
                                FollowSomeoneCard(
                                    onPickArtists = { toaster.show(pickArtistsSoon) },
                                    modifier = Modifier.padding(top = Spacing.s4),
                                )
                            } else {
                                Column {
                                    SectionHeader(
                                        title = stringResource(R.string.home_your_artists),
                                        actionLabel = stringResource(R.string.components_see_all),
                                        onClick = { toaster.show(followingSoon) },
                                    )
                                    Spacer(Modifier.height(Spacing.s2))
                                    ArtistRail(
                                        artists = state.artists,
                                        selectedId = state.selectedArtist?.id,
                                        onSelect = onSelectArtist,
                                        onLongClick = onArtistLongClick,
                                    )
                                }
                            }
                        }
                        item(key = "songs") {
                            SongsSection(
                                state = state,
                                nowPlayingId = nowPlayingId,
                                isPlaying = isPlaying,
                                onClearArtist = onClearArtist,
                                onPlay = onPlay,
                                onSongLongClick = onSongLongClick,
                                // Still while Now Playing covers Home.
                                motionPlaying = !navigator.isNowPlayingOpen,
                                modifier = Modifier.padding(top = SectionGap),
                            )
                        }
                        val genres = state.genreTiles
                        if (genres.isNotEmpty()) {
                            item(key = "genres") {
                                Column(Modifier.padding(top = SectionGap)) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_genres),
                                        actionLabel = stringResource(R.string.home_all_genres),
                                        onClick = { navigator.open(Route.AllGenres) },
                                    )
                                    Spacer(Modifier.height(Spacing.s2))
                                    GenreRail(
                                        genres = genres,
                                        onOpen = { navigator.open(Route.Genre(it.id, it.name, it.image)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// The tab's top bar: "Home", then Activity (not built yet) and your account.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    user: AppUser?,
    onActivity: () -> Unit,
    onLogOut: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.home_title)) },
        actions = {
            BarIconButton(
                icon = R.drawable.ic_notifications,
                contentDescription = stringResource(R.string.home_activity),
                onClick = onActivity,
            )
            AccountButton(
                name = user?.name,
                email = user?.email,
                // Clerk gives everyone a picture; a made-up one would hide the orange initial.
                photoUrl = user?.imageUrl?.takeIf { user.hasPhoto },
                onLogOut = onLogOut,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        scrollBehavior = scrollBehavior,
    )
}

// The chart (or the picked artist's top songs) under its title. Picking or clearing an artist
// fades the new list in with a small rise (a plain fade when animations are off).
@Composable
private fun SongsSection(
    state: HomeState,
    nowPlayingId: String?,
    isPlaying: Boolean,
    onClearArtist: () -> Unit,
    onPlay: (songs: List<RankedSong>, index: Int) -> Unit,
    onSongLongClick: ((Track) -> Unit)?,
    motionPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val rise = with(LocalDensity.current) { 10.dp.roundToPx() }
    Column(modifier) {
        SongsHeader(selectedArtist = state.selectedArtist, onClear = onClearArtist)
        Spacer(Modifier.height(Spacing.s2))
        AnimatedContent(
            targetState = state.selectedArtist?.id,
            transitionSpec = {
                val fade = fadeIn(tween(Motion.CONTENT_SWAP, easing = Motion.EaseOut))
                val enter = if (reduceMotion) fade else fade + slideInVertically(tween(Motion.CONTENT_SWAP, easing = Motion.EaseOut)) { rise }
                enter togetherWith fadeOut(tween(Motion.FAST, easing = Motion.EaseOut))
            },
            label = "songs",
        ) { artistId ->
            when (val songs = state.songs(artistId)) {
                HomeSongs.Loading -> SongsSkeleton()
                is HomeSongs.Message -> SongsMessage(stringResource(songs.text))
                is HomeSongs.Ready -> SongList(
                    songs = songs.songs,
                    nowPlayingId = nowPlayingId,
                    isPlaying = isPlaying,
                    onPlay = { index -> onPlay(songs.songs, index) },
                    onLongClick = onSongLongClick,
                    motion = state.motion,
                    motionPlaying = motionPlaying,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview(heightDp = 1400)
@Composable
private fun HomeContentPreview() {
    PreviewSurface {
        CompositionLocalProvider(LocalNavigator provides Navigator(), LocalToaster provides Toaster()) {
            HomeContent(
                state = HomeSamples.loaded,
                user = HomeSamples.user,
                nowPlayingId = HomeSamples.chart[4].id,
                isPlaying = true,
                onSelectArtist = {},
                onClearArtist = {},
                onPlay = { _, _ -> },
                onRetry = {},
                onRefresh = {},
                onLogOut = {},
            )
        }
    }
}
