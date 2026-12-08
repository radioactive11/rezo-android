package com.radioactive11.rezo.ui.library

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.library.LibraryFilter
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.library.LibrarySort
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.RezoFilterChip
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * The Library tab (iOS Library handoff 38b "Grid"): a large title with + for a new playlist, the
 * filter chips, a sort row with a grid/list switch, then everything you've saved as a two-up grid
 * of covers (or a list), pinned first. Tap an item to open it. Pull down to refresh.
 *
 * Not here until rezo-srv has them: albums, downloads, public playlists, listen-only roles, and
 * invites sent to you (the handoff's invite card needs GET /me/invites; people join with the
 * invite link instead).
 */
@Composable
fun LibraryScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as Application
    val model: LibraryViewModel = viewModel { LibraryViewModel(app) }
    val state by model.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    val scope = rememberCoroutineScope()
    // Which sheet is up: "new", "sort" or "invite:<playlist id>". Kept through rotation.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    LibraryContent(
        state = state,
        onFilter = model::setFilter,
        onOpenSort = { sheet = SHEET_SORT },
        onToggleLayout = model::toggleLayout,
        onNewPlaylist = { sheet = SHEET_NEW },
        onOpen = { item ->
            item.playlist?.let { navigator.open(Route.Playlist(it.id, item.name)) }
            item.artist?.let { navigator.open(Route.Artist(it.amId, it.title)) }
        },
        onLongClick = { item ->
            item.playlist?.let { menus.open(MenuSubject.Playlist(it)) }
            item.artist?.let { menus.open(MenuSubject.Artist(it)) }
        },
        onRefresh = model::refresh,
        modifier = modifier,
    )

    val open = sheet
    when {
        open == SHEET_NEW -> NewPlaylistSheet(
            onDismiss = { sheet = null },
            creating = creating,
            onCreate = { title, collaborative ->
                creating = true
                scope.launch {
                    val playlist = model.create(title, collaborative)
                    creating = false
                    if (playlist == null) return@launch
                    if (collaborative) {
                        // Collaborative: straight on to inviting people.
                        sheet = SHEET_INVITE + playlist.id
                    } else {
                        // Private: its page, ready for a description and then songs.
                        sheet = null
                        navigator.open(Route.Playlist(playlist.id, playlist.title, edit = true))
                    }
                }
            },
        )
        open == SHEET_SORT -> SortSheet(sort = state.sort, onSort = model::setSort, onDismiss = { sheet = null })
        open != null && open.startsWith(SHEET_INVITE) -> InviteSheetHost(
            playlistId = open.removePrefix(SHEET_INVITE),
            onDismiss = { sheet = null },
        )
    }
}

private const val SHEET_NEW = "new"
private const val SHEET_SORT = "sort"
private const val SHEET_INVITE = "invite:"

/**
 * Draws the Library tab from [state]. [onOpen] opens a playlist's or an artist's page;
 * [onLongClick] opens an item's long-press menu (null in previews).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryContent(
    state: LibraryUiState,
    onFilter: (LibraryFilter?) -> Unit,
    onOpenSort: () -> Unit,
    onToggleLayout: () -> Unit,
    onNewPlaylist: () -> Unit,
    onOpen: (LibraryItem) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: ((LibraryItem) -> Unit)? = null,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    // Big text gets the list, so names have room (the iPhone app does the same past XL).
    val bigText = LocalDensity.current.fontScale >= 1.3f
    val showsGrid = state.layout == LibraryLayout.GRID && !bigText

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { LibraryTopBar(scrollBehavior, onNewPlaylist) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when (state.phase) {
                LibraryPhase.LOADING -> LibrarySkeleton()
                LibraryPhase.FAILED -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorState(title = stringResource(R.string.library_failed), onRetry = onRefresh)
                }
                LibraryPhase.LOADED -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (showsGrid) 2 else 1),
                        contentPadding = PaddingValues(bottom = Spacing.s10),
                        verticalArrangement = Arrangement.spacedBy(if (showsGrid) Spacing.s7 else 0.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "tools", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(top = Spacing.s2)) {
                                FilterChips(state.filter, onFilter)
                                SortRow(state.sort, showsGrid, showToggle = !bigText, onOpenSort, onToggleLayout)
                            }
                        }
                        if (state.items.isEmpty()) {
                            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                LibraryEmpty(filtered = state.filter != null, onShowEverything = { onFilter(null) }, onNewPlaylist = onNewPlaylist)
                            }
                        }
                        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                            val text = libraryItemText(item)
                            val click = { onOpen(item) }
                            val longClick = onLongClick?.let { { it(item) } }
                            if (showsGrid) {
                                // Two columns 14dp apart, 20dp in from the edges.
                                val left = index % 2 == 0
                                LibraryTile(
                                    item = item,
                                    text = text,
                                    onClick = click,
                                    onLongClick = longClick,
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(start = if (left) Spacing.screenEdge else 7.dp, end = if (left) 7.dp else Spacing.screenEdge),
                                )
                            } else {
                                LibraryRow(item = item, text = text, onClick = click, onLongClick = longClick, modifier = Modifier.animateItem())
                            }
                        }
                    }
                }
            }
        }
    }
}

// "Library", collapsing to a small title as the page scrolls, with + for a new playlist.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTopBar(scrollBehavior: TopAppBarScrollBehavior, onNewPlaylist: () -> Unit) {
    LargeTopAppBar(
        title = { Text(stringResource(R.string.library_title)) },
        actions = {
            IconButton(onClick = onNewPlaylist) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.library_new_playlist))
            }
        },
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

// Playlists, Shared, Artists. When one is on, the others hide behind an ✕ that clears it (as in
// Apple Music and Spotify).
@Composable
private fun FilterChips(filter: LibraryFilter?, onFilter: (LibraryFilter?) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val label = stringResource(R.string.library_filters)
    LazyRow(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        contentPadding = PaddingValues(horizontal = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (filter != null) {
            item(key = "clear") {
                ClearFilterChip(
                    onClick = { onFilter(null) },
                    contentDescription = stringResource(R.string.library_show_everything),
                    modifier = Modifier.animateItem(),
                )
            }
        }
        items(LibraryFilter.entries.filter { filter == null || it == filter }, key = { it.name }) { option ->
            RezoFilterChip(
                label = stringResource(option.label),
                selected = filter == option,
                onClick = {
                    haptics.select()
                    onFilter(if (filter == option) null else option)
                },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

private val LibraryFilter.label: Int
    get() = when (this) {
        LibraryFilter.PLAYLISTS -> R.string.library_filter_playlists
        LibraryFilter.SHARED -> R.string.library_filter_shared
        LibraryFilter.ARTISTS -> R.string.library_filter_artists
    }

// The current sort (opens the Sort sheet) and the grid/list switch.
@Composable
private fun SortRow(
    sort: LibrarySort,
    showsGrid: Boolean,
    showToggle: Boolean,
    onOpenSort: () -> Unit,
    onToggleLayout: () -> Unit,
) {
    val haptics = rememberHaptics()
    val sortName = stringResource(sort.label)
    val sortSpoken = stringResource(R.string.library_sort_by_spoken, sortName)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.s4, end = Spacing.s2, top = Spacing.s2, bottom = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onOpenSort, modifier = Modifier.semantics { contentDescription = sortSpoken }) {
            Icon(
                painterResource(R.drawable.ic_swap_vert),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = sortName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = Spacing.s3),
            )
        }
        Box(Modifier.weight(1f))
        if (showToggle) {
            IconButton(onClick = {
                haptics.select()
                onToggleLayout()
            }) {
                Icon(
                    painterResource(if (showsGrid) R.drawable.ic_view_list else R.drawable.ic_grid_view),
                    contentDescription = stringResource(if (showsGrid) R.string.library_show_list else R.string.library_show_grid),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

// Nothing to show: with a filter on, a way back to everything; otherwise a way to make a playlist.
@Composable
private fun LibraryEmpty(filtered: Boolean, onShowEverything: () -> Unit, onNewPlaylist: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.library_empty),
        message = if (filtered) null else stringResource(R.string.library_empty_message),
        icon = R.drawable.ic_library_music,
        actionLabel = stringResource(if (filtered) R.string.library_show_everything else R.string.library_new_playlist),
        onAction = if (filtered) onShowEverything else onNewPlaylist,
    )
}

// Grey shapes in the places of the chips, the sort row and the covers while the library loads.
@Composable
private fun LibrarySkeleton() {
    val label = stringResource(R.string.library_loading)
    Column(Modifier.fillMaxSize().semantics(mergeDescendants = true) { contentDescription = label }) {
        Row(
            Modifier.padding(horizontal = Spacing.screenEdge).padding(top = Spacing.s2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            listOf(92, 80, 76).forEach { width -> Skeleton(Modifier.width(width.dp).height(32.dp), CircleShape) }
        }
        Skeleton(Modifier.padding(horizontal = Spacing.screenEdge, vertical = 19.dp).width(110.dp).height(18.dp))
        repeat(3) {
            Row(
                Modifier.padding(horizontal = Spacing.screenEdge).padding(bottom = Spacing.s7),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                        Skeleton(Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(Radius.lg))
                        Skeleton(Modifier.width(110.dp).height(14.dp))
                        Skeleton(Modifier.width(80.dp).heightIn(min = 12.dp))
                    }
                }
            }
        }
    }
}

@Preview(heightDp = 900)
@Composable
private fun LibraryPreview() {
    PreviewSurface {
        LibraryContent(
            state = LibraryUiState(phase = LibraryPhase.LOADED, items = LibrarySamples.items),
            onFilter = {},
            onOpenSort = {},
            onToggleLayout = {},
            onNewPlaylist = {},
            onOpen = {},
            onRefresh = {},
        )
    }
}
