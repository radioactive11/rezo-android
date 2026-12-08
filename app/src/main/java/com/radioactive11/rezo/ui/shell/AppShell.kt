package com.radioactive11.rezo.ui.shell

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.radioactive11.rezo.ui.album.AlbumScreen
import com.radioactive11.rezo.ui.artist.ArtistScreen
import com.radioactive11.rezo.ui.artist.DiscographyScreen
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.ToastHost
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.home.FollowingScreen
import com.radioactive11.rezo.ui.home.HomeScreen
import com.radioactive11.rezo.ui.home.PickArtistsScreen
import com.radioactive11.rezo.ui.library.LibraryScreen
import com.radioactive11.rezo.ui.library.PlaylistScreen
import com.radioactive11.rezo.ui.menus.ItemMenuHost
import com.radioactive11.rezo.ui.menus.ItemMenus
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.player.MiniPlayer
import com.radioactive11.rezo.ui.player.NowPlayingOverlay
import com.radioactive11.rezo.ui.search.AllGenresScreen
import com.radioactive11.rezo.ui.search.GenreScreen
import com.radioactive11.rezo.ui.search.SearchScreen
import com.radioactive11.rezo.ui.search.TopPlaylistScreen
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * The signed-in app (the iPhone app's AppShell): the open page of the current tab, the mini player
 * and the navigation bar (Home, Search, Library) under it, and Now Playing over everything once
 * it's opened. Each tab keeps its own pages ([Navigator]); any screen opens a page with
 * `LocalNavigator.current.open(…)`, shows a notice with `LocalToaster.current.show(…)` and opens an
 * item's long-press menu with `LocalItemMenus.current.open(…)`.
 *
 * Pages draw edge to edge: they may put art under the status bar, and a top bar pads itself below
 * it. The bottom is handled here: pages end above the mini player and the navigation bar, which
 * itself sits above the phone's gesture bar or buttons.
 */
@Composable
fun AppShell(
    modifier: Modifier = Modifier,
    navigator: Navigator = rememberNavigator(),
    toaster: Toaster = remember { Toaster() },
    menus: ItemMenus = remember { ItemMenus() },
) {
    // The mini player and navigation bar's height, to keep notices above them.
    var bottomBarHeight by remember { mutableIntStateOf(0) }

    CompositionLocalProvider(LocalNavigator provides navigator, LocalToaster provides toaster, LocalItemMenus provides menus) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                // Pages handle the top themselves (art under the status bar), so only the bottom bar
                // takes space here.
                contentWindowInsets = WindowInsets(0),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column(Modifier.onSizeChanged { bottomBarHeight = it.height }) {
                        // The navigation bar keeps clear of side insets itself; the mini player
                        // needs telling (buttons at the side in landscape).
                        MiniPlayer(
                            onExpand = { navigator.openNowPlaying() },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        )
                        TabBar(selected = navigator.tab, onSelect = navigator::select)
                    }
                },
            ) { padding ->
                Pages(
                    navigator = navigator,
                    modifier = Modifier
                        .padding(padding)
                        // Tell pages inside that the bottom is taken care of, so their own Scaffolds
                        // and inset paddings don't add the gesture bar's space a second time.
                        .consumeWindowInsets(padding)
                        // Sideways insets (a camera cutout or buttons at the side in landscape).
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                )
            }

            NowPlayingOverlay(expanded = navigator.isNowPlayingOpen, onCollapse = navigator::closeNowPlaying)

            // Long-press menus open as sheets over everything, Now Playing included.
            ItemMenuHost(menus)

            // Notices sit just above the mini player and navigation bar (or the keyboard, if it's
            // higher), or near the top while Now Playing covers the screen.
            val bottomBar = with(LocalDensity.current) { bottomBarHeight.toDp() }
            ToastHost(
                toaster = toaster,
                modifier = if (navigator.isNowPlayingOpen) {
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets(bottom = bottomBar).union(WindowInsets.ime))
                        .padding(bottom = Spacing.s4)
                },
            )
        }
    }
}

// The navigation bar: Home, Search, Library. The selected tab is orange, with its solid icon.
@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Tab.entries.forEach { tab ->
            val isSelected = tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        painter = painterResource(if (isSelected) tab.selectedIcon else tab.icon),
                        contentDescription = null,
                    )
                },
                label = { Text(stringResource(tab.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = Palette.accentSoft,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

// The open pages. Home's pages always sit at the bottom of the list, then the current tab's (when
// it isn't Home): so Android's back gesture, at a tab's first page, previews and returns to Home,
// as the Navigator's back() does.
@Composable
private fun Pages(navigator: Navigator, modifier: Modifier = Modifier) {
    val byTab = Tab.entries.associateWith { tab -> rememberTabEntries(navigator, tab) }
    val entries = if (navigator.tab == Tab.Home) {
        byTab.getValue(Tab.Home)
    } else {
        byTab.getValue(Tab.Home) + byTab.getValue(navigator.tab)
    }
    NavDisplay(
        entries = entries,
        modifier = modifier,
        onBack = { navigator.back() },
        transitionSpec = { if (navigator.lastChangeWasTabSwitch) tabSwitch() else forward() },
        popTransitionSpec = { if (navigator.lastChangeWasTabSwitch) tabSwitch() else backward() },
        predictivePopTransitionSpec = { backward() },
    )
}

// One tab's pages, each with its own saved scroll positions and text (rememberSaveable) and its own
// ViewModels, which are cleared when the page is closed. A page's key includes the tab and its place
// in the list, so the same album open in two tabs (or twice in one) gets separate state.
@Composable
private fun rememberTabEntries(navigator: Navigator, tab: Tab): List<NavEntry<NavKey>> {
    val stack = navigator.backStack(tab)
    val entries = stack.mapIndexed { index, key ->
        val entry = screens(key)
        NavEntry(key, contentKey = "${tab.name}/$index/$key", metadata = entry.metadata) { entry.Content() }
    }
    return rememberDecoratedNavEntries(
        entries = entries,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
    )
}

// Which screen draws each route.
private val screens = entryProvider<NavKey> {
    entry<Route.Home> { HomeScreen() }
    entry<Route.Search> { SearchScreen() }
    entry<Route.Library> { LibraryScreen() }
    entry<Route.Artist> { ArtistScreen(id = it.id, name = it.name) }
    entry<Route.Discography> { DiscographyScreen(artistId = it.artistId, artistName = it.artistName) }
    entry<Route.Album> { AlbumScreen(id = it.id, title = it.title) }
    entry<Route.Playlist> { PlaylistScreen(id = it.id, name = it.name, startEditing = it.edit) }
    entry<Route.Genre> { GenreScreen(id = it.id, name = it.name, imageUrl = it.imageUrl) }
    entry<Route.AllGenres> { AllGenresScreen() }
    entry<Route.TopPlaylist> { TopPlaylistScreen(id = it.id, name = it.name) }
    entry<Route.Following> { FollowingScreen() }
    entry<Route.PickArtists> { PickArtistsScreen() }
}

// Material's "shared axis": the new page slides in a little from the side as it fades in, the old
// one slides the other way as it fades out. Backward is the mirror image.
private fun AnimatedContentTransitionScope<Scene<NavKey>>.forward(): ContentTransform =
    (slideInHorizontally(tween(Motion.SLOW, easing = Motion.EaseOut)) { it / 10 } +
        fadeIn(tween(Motion.BASE, delayMillis = Motion.FAST / 2, easing = Motion.EaseOut)))
        .togetherWith(
            slideOutHorizontally(tween(Motion.SLOW, easing = Motion.EaseOut)) { -it / 10 } +
                fadeOut(tween(Motion.FAST, easing = Motion.EaseOut)),
        )

private fun AnimatedContentTransitionScope<Scene<NavKey>>.backward(): ContentTransform =
    (slideInHorizontally(tween(Motion.SLOW, easing = Motion.EaseOut)) { -it / 10 } +
        fadeIn(tween(Motion.BASE, delayMillis = Motion.FAST / 2, easing = Motion.EaseOut)))
        .togetherWith(
            slideOutHorizontally(tween(Motion.SLOW, easing = Motion.EaseOut)) { it / 10 } +
                fadeOut(tween(Motion.FAST, easing = Motion.EaseOut)),
        )

// Switching tabs isn't moving forward or back, so it cross-fades in place (Material's "fade through").
private fun AnimatedContentTransitionScope<Scene<NavKey>>.tabSwitch(): ContentTransform =
    fadeIn(tween(Motion.BASE, delayMillis = Motion.FAST / 2, easing = Motion.EaseOut))
        .togetherWith(fadeOut(tween(Motion.FAST, easing = Motion.EaseOut)))
