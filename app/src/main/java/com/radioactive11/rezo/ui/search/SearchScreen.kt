package com.radioactive11.rezo.ui.search

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * The Search tab's first page: the Explore feed under a search bar, and the search layer over it
 * while you search (handoff 05_explore_22c, the iPhone app's SearchView). Tapping the Search tab
 * again on this page opens the search with the cursor in the field.
 */
@Composable
fun SearchScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as Application
    val model = viewModel { SearchViewModel(app) }
    val explore by model.explore.collectAsStateWithLifecycle()
    val search by model.search.collectAsStateWithLifecycle()
    val playing by model.playing.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val toaster = LocalToaster.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchBar = rememberSearchBarState()
    val haptics = rememberHaptics()

    // The Search tab tapped again: straight to the search field (or back into it, if the search is
    // already open).
    var focusAsks by remember { mutableIntStateOf(0) }
    LaunchedEffect(navigator.searchFocusRequested) {
        if (navigator.consumeSearchFocusRequest()) {
            focusAsks += 1
            searchBar.animateToExpanded()
        }
    }

    val playlistsSoon = stringResource(R.string.search_playlists_soon)
    val exploreActions = remember(model, navigator, toaster, haptics, menus) {
        ExploreActions(
            onPlaySongs = { songs, index, name ->
                haptics.tap()
                model.playSongsChart(songs, index, name)
            },
            onPlayAlbums = {
                haptics.tap()
                model.playAlbumsChart(it)
            },
            onOpenAlbum = { navigator.open(Route.Album(it.amId, it.name)) },
            onPlaylist = { toaster.show(playlistsSoon) },
            onGenre = { navigator.open(Route.Genre(it.id, it.name, it.image)) },
            onAllGenres = { navigator.open(Route.AllGenres) },
            onRetry = model::retryExplore,
            onMenu = { menus.open(it) },
        )
    }
    val searchActions = remember(model, navigator, keyboard, haptics, menus) {
        SearchActions(
            onRecent = { item ->
                when (item) {
                    is RecentSearches.Item.Query -> model.searchAgain(item.text)
                    is RecentSearches.Item.Artist -> {
                        keyboard?.hide()
                        navigator.open(Route.Artist(item.opened.id, item.opened.title))
                    }
                    is RecentSearches.Item.Album -> {
                        keyboard?.hide()
                        navigator.open(Route.Album(item.opened.id, item.opened.title))
                    }
                    is RecentSearches.Item.Song -> {
                        haptics.tap()
                        model.playRecent(item)
                    }
                }
            },
            onRemoveRecent = model::removeRecent,
            onClearRecents = model::clearRecents,
            onSong = {
                haptics.tap()
                model.playSong(it)
            },
            onArtist = { artist ->
                model.openedArtist(artist)
                keyboard?.hide()
                navigator.open(Route.Artist(artist.amId, artist.title))
            },
            onAlbum = { album ->
                model.openedAlbum(album)
                keyboard?.hide()
                navigator.open(Route.Album(album.amId, album.title))
            },
            onPlayTop = {
                haptics.tap()
                model.playTop(it)
            },
            onRetry = model::retrySearch,
            onMenu = {
                keyboard?.hide()
                menus.open(it)
            },
        )
    }

    SearchContent(
        explore = explore,
        search = search,
        query = model.query,
        searchBar = searchBar,
        playing = playing,
        exploreActions = exploreActions,
        searchActions = searchActions,
        onSubmit = model::submit,
        onRefresh = { model.loadExplore() },
        modifier = modifier,
        focusAsks = focusAsks,
    )
}

/**
 * Draws the Search tab's first page from plain state: the Explore feed, the search bar pinned over
 * it, and (while [searchBar] is expanded) the search layer: Recent while [query] is empty, live
 * results as you type.
 *
 * The layer sits in the page, under the status bar and over the feed, rather than in a window of
 * its own: the mini player, the navigation bar and notices stay in view while you search, and the
 * feed keeps its place underneath. [focusAsks] goes up each time the Search tab asks for the
 * cursor in the field.
 */
@Composable
fun SearchContent(
    explore: ExploreState,
    search: SearchState,
    query: TextFieldState,
    searchBar: SearchBarState,
    playing: NowPlaying,
    exploreActions: ExploreActions,
    searchActions: SearchActions,
    onSubmit: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    focusAsks: Int = 0,
) {
    val scope = rememberCoroutineScope()
    val expanded = searchBar.targetValue == SearchBarValue.Expanded
    // Closing clears the field and returns to the feed where you left it.
    val close: () -> Unit = {
        query.clearText()
        scope.launch { searchBar.animateToCollapsed() }
    }
    BackHandler(enabled = expanded, onBack = close)

    // The bar's height plus its margins, under the status bar: where the feed starts.
    val barSpace = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        SearchBarDefaults.InputFieldHeight + Spacing.s4 * 2

    Box(modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
        // Under the search layer, the feed and the bar are out of TalkBack's reach.
        val underLayer = if (expanded) Modifier.clearAndSetSemantics {} else Modifier
        val refresh = rememberPullToRefreshState()
        PullToRefreshBox(
            modifier = underLayer,
            isRefreshing = explore.refreshing,
            onRefresh = onRefresh,
            state = refresh,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refresh,
                    isRefreshing = explore.refreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = barSpace),
                )
            },
        ) {
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = barSpace, bottom = Spacing.s10),
            ) {
                exploreFeed(explore, playing, exploreActions)
            }
        }

        // Pinned at the top over the feed, which scrolls away under it.
        Box(
            underLayer
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(horizontal = Spacing.cardEdge, vertical = Spacing.s4)
                .semantics { traversalIndex = -1f },
        ) {
            SearchBar(
                state = searchBar,
                inputField = { SearchField(query, searchBar, expanded = false, onSubmit = onSubmit, onClose = close) },
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(240, easing = Motion.EaseOut)),
            exit = fadeOut(tween(Motion.BASE, easing = Motion.EaseOut)),
        ) {
            SearchLayer(query, searchBar, search, playing, searchActions, onSubmit, close, focusAsks)
        }
    }
}

// The search layer: the field (with a back arrow that closes it), then Recent or the results.
// Scrolling the list puts the keyboard away.
@Composable
private fun SearchLayer(
    query: TextFieldState,
    searchBar: SearchBarState,
    search: SearchState,
    playing: NowPlaying,
    actions: SearchActions,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    focusAsks: Int,
) {
    // The cursor goes in the field when the layer opens, and when the Search tab asks for it, but
    // not when coming back to results (from an album opened in them), which would bring the
    // keyboard up over them.
    val focus = remember { FocusRequester() }
    var answered by remember { mutableIntStateOf(focusAsks) }
    LaunchedEffect(focusAsks) {
        if (query.text.isEmpty() || focusAsks != answered) focus.requestFocus()
        answered = focusAsks
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val hideKeyboardOnScroll = remember(keyboard) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) keyboard?.hide()
                return Offset.Zero
            }
        }
    }

    val typed = query.text.toString().trim()
    val results = search.results
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Touches anywhere on the layer stay on it, never reaching the feed underneath.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Box(Modifier.statusBarsPadding().padding(horizontal = Spacing.cardEdge, vertical = Spacing.s4)) {
            Surface(shape = SearchBarDefaults.inputFieldShape, color = SearchBarDefaults.colors().containerColor) {
                SearchField(
                    query = query,
                    searchBar = searchBar,
                    expanded = true,
                    onSubmit = onSubmit,
                    onClose = onClose,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).imePadding().nestedScroll(hideKeyboardOnScroll),
            contentPadding = PaddingValues(top = Spacing.s2, bottom = Spacing.s8),
        ) {
            if (typed.isEmpty()) {
                recentList(search.recents, actions)
            } else {
                searchResults(results, stale = results != null && results.query != typed, playing, actions)
            }
        }
    }
}

// The search field, in the bar (a magnifying glass in front) and in the layer (a back arrow, and an
// × to clear what's typed). Search on the keyboard keeps the results and puts the keyboard away.
@Composable
private fun SearchField(
    query: TextFieldState,
    searchBar: SearchBarState,
    expanded: Boolean,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    SearchBarDefaults.InputField(
        textFieldState = query,
        searchBarState = searchBar,
        onSearch = {
            onSubmit()
            keyboard?.hide()
        },
        modifier = modifier,
        placeholder = { Text(stringResource(R.string.search_placeholder)) },
        leadingIcon = {
            if (expanded) {
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.search_close))
                }
            } else {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null)
            }
        },
        trailingIcon = if (expanded && query.text.isNotEmpty()) {
            {
                IconButton(onClick = { query.clearText() }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_clear_query))
                }
            }
        } else {
            null
        },
    )
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun SearchFeedPreview() {
    ScreenPreview {
        SearchContent(
            explore = SearchSamples.explore,
            search = SearchState(recents = SearchSamples.recents),
            query = remember { TextFieldState() },
            searchBar = rememberSearchBarState(),
            playing = NowPlaying(trackId = "s2"),
            exploreActions = ExploreActions(),
            searchActions = SearchActions(),
            onSubmit = {},
            onRefresh = {},
        )
    }
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun SearchResultsPreview() {
    ScreenPreview {
        SearchContent(
            explore = SearchSamples.explore,
            search = SearchState(results = SearchSamples.results),
            query = remember { TextFieldState("nova") },
            searchBar = rememberSearchBarState(SearchBarValue.Expanded),
            playing = NowPlaying(trackId = "r2", isPlaying = true),
            exploreActions = ExploreActions(),
            searchActions = SearchActions(),
            onSubmit = {},
            onRefresh = {},
        )
    }
}
