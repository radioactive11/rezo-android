package com.radioactive11.rezo.ui.artist

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.ui.components.CoverTile
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.RezoFilterChip
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Every release by an artist: All / Albums / Singles & EPs over a grid of covers, newest first (the
// iPhone app's DiscographyView), from Route.Discography. Each opens its album page.
@Composable
fun DiscographyScreen(artistId: String, artistName: String?, modifier: Modifier = Modifier) {
    val viewModel = viewModel { DiscographyViewModel(artistId, artistName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(DiscographyFilter.ALL) }
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val actions = remember(viewModel, navigator, menus) {
        DiscographyActions(
            onBack = { navigator.back() },
            onRetry = viewModel::load,
            onOpenRelease = { release -> navigator.open(Route.Album(release.id, release.title)) },
            onReleaseMenu = { release ->
                val name = viewModel.state.value.name.ifEmpty { null }
                menus.open(MenuSubject.Album(MenuAlbum.of(release, name, artistId)), showsArtist = false)
            },
        )
    }
    DiscographyContent(state, filter, onFilter = { filter = it }, actions = actions, modifier = modifier)
}

@Immutable
data class DiscographyState(
    val artistId: String,
    val name: String,
    // Newest first.
    val releases: Loadable<List<Release>> = Loadable.Loading,
)

// The filter chips over the grid.
enum class DiscographyFilter(@StringRes val label: Int, @StringRes val empty: Int) {
    ALL(R.string.artist_filter_all, R.string.artist_no_releases),
    ALBUMS(R.string.artist_filter_albums, R.string.artist_no_albums),
    SINGLES(R.string.artist_filter_singles, R.string.artist_no_singles),
    ;

    fun matches(release: Release): Boolean = when (this) {
        ALL -> true
        ALBUMS -> release.kind == Release.Kind.ALBUM
        SINGLES -> release.kind != Release.Kind.ALBUM
    }
}

// What the page's taps do. [onReleaseMenu] is a cover's long-press menu (handoff 11).
@Immutable
data class DiscographyActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenRelease: (Release) -> Unit = {},
    val onReleaseMenu: ((Release) -> Unit)? = null,
)

@Composable
fun DiscographyContent(
    state: DiscographyState,
    filter: DiscographyFilter,
    onFilter: (DiscographyFilter) -> Unit,
    actions: DiscographyActions,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    Column(modifier.fillMaxSize()) {
        DetailTopBar(title = state.name, onBack = actions.onBack)
        val releases = state.releases
        when {
            releases is Loadable.Failed -> Box(Modifier.fillMaxSize()) {
                ErrorState(onRetry = actions.onRetry, modifier = Modifier.align(Alignment.Center))
            }
            releases is Loadable.Loaded && releases.value.isEmpty() -> Box(Modifier.fillMaxSize()) {
                EmptyState(
                    title = stringResource(R.string.artist_no_releases),
                    icon = R.drawable.ic_album,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> ReleaseGrid(releases.valueOrNull, filter, onFilter, actions, gridState)
        }
    }
}

// The chips, then the covers two (or more, on a wide screen) to a row. Null [releases]: still
// loading, so grey tiles stand in.
@Composable
private fun ReleaseGrid(
    releases: List<Release>?,
    filter: DiscographyFilter,
    onFilter: (DiscographyFilter) -> Unit,
    actions: DiscographyActions,
    gridState: LazyGridState,
) {
    val haptics = rememberHaptics()
    val shown = releases?.filter(filter::matches)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        state = gridState,
        contentPadding = PaddingValues(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.s4, bottom = Spacing.s10),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
        verticalArrangement = Arrangement.spacedBy(Spacing.s7),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "filters", span = { GridItemSpan(maxLineSpan) }, contentType = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                DiscographyFilter.entries.forEach { option ->
                    RezoFilterChip(
                        label = stringResource(option.label),
                        selected = option == filter,
                        onClick = {
                            haptics.select()
                            onFilter(option)
                        },
                    )
                }
            }
        }
        when {
            shown == null -> items(6, contentType = { "skeleton" }) { GridTileSkeleton() }
            shown.isEmpty() -> item(key = "empty-${filter.name}", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(title = stringResource(filter.empty), icon = R.drawable.ic_album, modifier = Modifier.animateItem())
            }
            else -> items(shown, key = { it.id }, contentType = { "release" }) { release ->
                CoverTile(
                    title = release.title,
                    subtitle = release.kindAndYear(),
                    artworkUrl = release.image,
                    onClick = { actions.onOpenRelease(release) },
                    onLongClick = actions.onReleaseMenu?.let { { it(release) } },
                    width = null,
                    shape = RoundedCornerShape(Radius.tile),
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun GridTileSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        Skeleton(Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(Radius.tile))
        Skeleton(Modifier.width(96.dp).height(12.dp))
    }
}

class DiscographyViewModel(private val artistId: String, artistName: String?) : ViewModel() {
    private val _state = MutableStateFlow(DiscographyState(artistId, artistName.orEmpty()))
    val state: StateFlow<DiscographyState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        load()
        // A link that didn't know the name: ask for it, for the top bar.
        if (artistName.isNullOrEmpty()) {
            viewModelScope.launch {
                try {
                    val artist = AppGraph.api.artist(artistId)
                    _state.update { it.copy(name = artist.title) }
                } catch (_: ApiError) {
                    // The grid works without it.
                }
            }
        }
    }

    // Each page of releases shows as it arrives.
    fun load() {
        loading?.cancel()
        _state.update { it.copy(releases = Loadable.Loading) }
        loading = viewModelScope.launch {
            AppGraph.api.artistAlbumsPaged(artistId)
                .catch { error ->
                    if (error !is ApiError) throw error
                    _state.update { it.copy(releases = Loadable.Failed) }
                }
                .collect { albums ->
                    _state.update { it.copy(releases = Loadable.Loaded(Release.newestFirst(albums.map(::Release)))) }
                }
        }
    }
}

@Preview(heightDp = 900)
@Composable
private fun DiscographyPreview() {
    PreviewSurface {
        DiscographyContent(
            state = DiscographyState("okomi", "Okomi", Loadable.Loaded(ArtistSamples.releases)),
            filter = DiscographyFilter.ALL,
            onFilter = {},
            actions = DiscographyActions(),
        )
    }
}
