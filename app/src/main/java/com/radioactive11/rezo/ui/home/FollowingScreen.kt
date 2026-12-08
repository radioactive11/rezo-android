package com.radioactive11.rezo.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.BackButton
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.LoadingState
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Everyone you follow, newest first (Home's "See all" next to Your artists). Tap an artist for
 * their page; a long press opens their menu. Pull down to load the list again. Following no one
 * offers Pick artists, as Home does.
 *
 * Not in the iPhone app or on the web yet, so it follows All genres' layout: a large title that
 * shrinks into the top bar, then Library's rows with round photos.
 */
@Composable
fun FollowingScreen(modifier: Modifier = Modifier) {
    val library by AppGraph.library.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }

    FollowingContent(
        artists = library.artists,
        phase = library.phase,
        refreshing = refreshing,
        onBack = { navigator.back() },
        onArtist = { navigator.open(Route.Artist(it.amId, it.title)) },
        onArtistLongClick = { menus.open(MenuSubject.Artist(it)) },
        onPickArtists = { navigator.open(Route.PickArtists) },
        onRefresh = {
            scope.launch {
                refreshing = true
                AppGraph.library.load()
                refreshing = false
            }
        },
        modifier = modifier,
    )
}

/**
 * Draws the Following page from plain values: [artists] in order, or the loading, failed or
 * nobody-yet state while there are none ([phase] is the library's). [onArtistLongClick] opens an
 * artist's menu; null (previews) does nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowingContent(
    artists: List<Artist>,
    phase: LibraryPhase,
    refreshing: Boolean,
    onBack: () -> Unit,
    onArtist: (Artist) -> Unit,
    onPickArtists: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onArtistLongClick: ((Artist) -> Unit)? = null,
) {
    val scrolling = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrolling.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.home_following), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scrolling,
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.s10)) {
                when {
                    artists.isNotEmpty() -> {
                        item(key = "count") {
                            Text(
                                text = pluralStringResource(R.plurals.home_following_count, artists.size, artists.size),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.screenEdge).padding(bottom = Spacing.s4),
                            )
                        }
                        items(artists, key = { it.amId }) { artist ->
                            FollowingRow(
                                artist = artist,
                                onClick = { onArtist(artist) },
                                onLongClick = onArtistLongClick?.let { { it(artist) } },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    phase == LibraryPhase.LOADING -> item(key = "loading") { LoadingState() }
                    phase == LibraryPhase.FAILED -> item(key = "failed") {
                        ErrorState(
                            title = stringResource(R.string.home_following_failed),
                            onRetry = onRefresh,
                            modifier = Modifier.padding(top = 96.dp),
                        )
                    }
                    else -> item(key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.home_follow_title),
                            message = stringResource(R.string.home_follow_message),
                            icon = R.drawable.ic_person,
                            actionLabel = stringResource(R.string.home_pick_artists),
                            onAction = onPickArtists,
                            modifier = Modifier.padding(top = 96.dp),
                        )
                    }
                }
            }
        }
    }
}

// One artist: their round photo, then their name over their main genre.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FollowingRow(artist: Artist, onClick: () -> Unit, onLongClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Spacing.screenEdge, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Artwork(
            url = artist.image?.takeIf { it.isNotBlank() },
            contentDescription = null,
            shape = ArtworkShape.Circle,
            fallbackIcon = R.drawable.ic_person,
            modifier = Modifier.size(56.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist.genreNames?.firstOrNull() ?: stringResource(R.string.home_artist),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(heightDp = 800)
@Composable
private fun FollowingPreview() {
    PreviewSurface {
        FollowingContent(
            artists = HomeSamples.loaded.artists,
            phase = LibraryPhase.LOADED,
            refreshing = false,
            onBack = {},
            onArtist = {},
            onPickArtists = {},
            onRefresh = {},
        )
    }
}
