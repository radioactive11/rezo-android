package com.radioactive11.rezo.ui.shell

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.radioactive11.rezo.R

// The app's tabs, in the order the navigation bar shows them, and the page each one starts on.
enum class Tab(
    val root: Route,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    Home(Route.Home, R.string.shell_tab_home, R.drawable.ic_home, R.drawable.ic_home_filled),
    Search(Route.Search, R.string.shell_tab_search, R.drawable.ic_search, R.drawable.ic_search_filled),
    Library(Route.Library, R.string.shell_tab_library, R.drawable.ic_library_music, R.drawable.ic_library_music_filled),
}

/**
 * Which tab is showing and the pages open in each, so any screen can open a page (the iPhone app's
 * Router). Each tab keeps its own list of open pages: open an album on Home, switch to Library and
 * back, and the album is still there. A page opens in the tab you're on.
 *
 * Get it with `LocalNavigator.current`:
 * - `open(Route.Album(id))` opens a page (and puts Now Playing away, so the page can be seen).
 * - `back()` goes back one page; from a tab's first page it goes to Home, the way Android apps do.
 * - `select(tab)` is a tap in the navigation bar. Tapping the tab you're on goes back to its first
 *   page; tapping Search again on its first page asks it to put the cursor in the search field.
 * - `openNowPlaying()` / `closeNowPlaying()` slide the full-screen player up and down.
 */
@Stable
class Navigator internal constructor(
    private val stacks: Map<Tab, NavBackStack<NavKey>>,
    private val tabState: MutableState<Tab>,
    private val nowPlayingState: MutableState<Boolean>,
) {
    // A navigator that isn't saved anywhere, for previews and tests. The app uses rememberNavigator().
    constructor() : this(
        stacks = Tab.entries.associateWith { NavBackStack(it.root) },
        tabState = mutableStateOf(Tab.Home),
        nowPlayingState = mutableStateOf(false),
    )

    // The tab that's showing.
    val tab: Tab get() = tabState.value

    // The page showing in the current tab.
    val current: Route get() = stack(tab).last()

    // The pages open in [tab], first page first.
    fun stack(tab: Tab): List<Route> = stacks.getValue(tab).map { it as Route }

    // Whether back() has somewhere to go. When it doesn't, Android's back closes the app.
    val canGoBack: Boolean
        get() = isNowPlayingOpen || stacks.getValue(tab).size > 1 || tab != Tab.Home

    // Whether the full-screen Now Playing is up.
    val isNowPlayingOpen: Boolean get() = nowPlayingState.value

    // Now Playing should show its lyrics when it next opens (the mini player's Lyrics). Now Playing
    // reads it with consumeLyricsRequest().
    var lyricsRequested by mutableStateOf(false)
        private set

    // The Search page should put the cursor in its search field (Search tapped again). The page reads
    // it with consumeSearchFocusRequest().
    var searchFocusRequested by mutableStateOf(false)
        private set

    // True when the last change was a tab switch rather than opening or leaving a page, so the shell
    // can cross-fade instead of sliding. Not state: it's read once, when the change animates.
    internal var lastChangeWasTabSwitch = false
        private set

    fun open(route: Route) {
        Tab.entries.firstOrNull { it.root == route }?.let { return select(it) }
        closeNowPlaying()
        val stack = stacks.getValue(tab)
        // A second tap on the same link (a double tap) opens it once.
        if (stack.lastOrNull() == route) return
        lastChangeWasTabSwitch = false
        stack.add(route)
    }

    // Goes back one step. Returns false when there's nowhere to go back to (Home's first page).
    fun back(): Boolean {
        if (isNowPlayingOpen) {
            closeNowPlaying()
            return true
        }
        val stack = stacks.getValue(tab)
        lastChangeWasTabSwitch = false
        return when {
            stack.size > 1 -> {
                stack.removeAt(stack.lastIndex)
                true
            }
            tab != Tab.Home -> {
                tabState.value = Tab.Home
                true
            }
            else -> false
        }
    }

    fun select(tab: Tab) {
        if (tab != this.tab) {
            lastChangeWasTabSwitch = true
            tabState.value = tab
            return
        }
        // The tab you're on: back to its first page, or (Search, already there) to the search field.
        val stack = stacks.getValue(tab)
        if (stack.size > 1) {
            lastChangeWasTabSwitch = false
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
        } else if (tab == Tab.Search) {
            searchFocusRequested = true
        }
    }

    fun openNowPlaying(showLyrics: Boolean = false) {
        if (showLyrics) lyricsRequested = true
        nowPlayingState.value = true
    }

    fun closeNowPlaying() {
        nowPlayingState.value = false
    }

    // Returns true once after openNowPlaying(showLyrics = true).
    fun consumeLyricsRequest(): Boolean = lyricsRequested.also { lyricsRequested = false }

    // Returns true once after Search was tapped again on its first page.
    fun consumeSearchFocusRequest(): Boolean = searchFocusRequested.also { searchFocusRequested = false }

    internal fun backStack(tab: Tab): NavBackStack<NavKey> = stacks.getValue(tab)
}

// The app's Navigator. AppShell provides it; screens use LocalNavigator.current.
val LocalNavigator = staticCompositionLocalOf<Navigator> {
    error("No Navigator here. Screens get one from AppShell; previews and tests can provide Navigator().")
}

/**
 * A Navigator whose open pages, tab and Now Playing state survive rotation, and Android closing the
 * app in the background (each route is saved as text, which is why routes hold only ids and names).
 */
@Composable
fun rememberNavigator(): Navigator {
    val home = rememberNavBackStack(Route.Home)
    val search = rememberNavBackStack(Route.Search)
    val library = rememberNavBackStack(Route.Library)
    val tab = rememberSaveable { mutableStateOf(Tab.Home) }
    val nowPlaying = rememberSaveable { mutableStateOf(false) }
    return remember(home, search, library, tab, nowPlaying) {
        Navigator(
            stacks = mapOf(Tab.Home to home, Tab.Search to search, Tab.Library to library),
            tabState = tab,
            nowPlayingState = nowPlaying,
        )
    }
}
