package com.radioactive11.rezo.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The rules for moving between pages and tabs (see Navigator).
class NavigatorTest {
    private val album = Route.Album("a1", "Saltwater Letters")
    private val artist = Route.Artist("r1", "Okomi")

    @Test
    fun opensPagesInTheCurrentTab() {
        val navigator = Navigator()
        navigator.open(album)
        navigator.select(Tab.Library)
        navigator.open(artist)

        assertEquals(listOf(Route.Home, album), navigator.stack(Tab.Home))
        assertEquals(listOf(Route.Library, artist), navigator.stack(Tab.Library))
        assertEquals(artist, navigator.current)
    }

    @Test
    fun eachTabKeepsItsPagesWhenYouSwitchAway() {
        val navigator = Navigator()
        navigator.open(album)
        navigator.select(Tab.Search)
        navigator.select(Tab.Home)

        assertEquals(album, navigator.current)
    }

    @Test
    fun tappingTheCurrentTabGoesBackToItsFirstPage() {
        val navigator = Navigator()
        navigator.open(album)
        navigator.open(artist)
        navigator.select(Tab.Home)

        assertEquals(listOf(Route.Home), navigator.stack(Tab.Home))
    }

    @Test
    fun tappingSearchAgainOnItsFirstPageAsksForTheSearchField() {
        val navigator = Navigator()
        navigator.select(Tab.Search)
        assertFalse(navigator.searchFocusRequested)

        navigator.select(Tab.Search)
        assertTrue(navigator.consumeSearchFocusRequest())
        assertFalse(navigator.consumeSearchFocusRequest())
    }

    @Test
    fun backLeavesThePageThenGoesHomeThenStops() {
        val navigator = Navigator()
        navigator.select(Tab.Library)
        navigator.open(album)

        assertTrue(navigator.back())
        assertEquals(Route.Library, navigator.current)
        assertTrue(navigator.back())
        assertEquals(Tab.Home, navigator.tab)
        assertFalse(navigator.canGoBack)
        assertFalse(navigator.back())
    }

    @Test
    fun openingAPageClosesNowPlaying() {
        val navigator = Navigator()
        navigator.openNowPlaying()
        navigator.open(album)

        assertFalse(navigator.isNowPlayingOpen)
        assertEquals(album, navigator.current)
    }

    @Test
    fun backClosesNowPlayingFirst() {
        val navigator = Navigator()
        navigator.open(album)
        navigator.openNowPlaying()

        assertTrue(navigator.back())
        assertFalse(navigator.isNowPlayingOpen)
        assertEquals(album, navigator.current)
    }

    @Test
    fun theSameLinkTappedTwiceOpensOnce() {
        val navigator = Navigator()
        navigator.open(album)
        navigator.open(album)

        assertEquals(listOf(Route.Home, album), navigator.stack(Tab.Home))
    }

    @Test
    fun openingATabsFirstPageSwitchesToThatTab() {
        val navigator = Navigator()
        navigator.open(Route.Library)

        assertEquals(Tab.Library, navigator.tab)
        assertEquals(listOf(Route.Home), navigator.stack(Tab.Home))
    }

    @Test
    fun lyricsRequestIsReadOnce() {
        val navigator = Navigator()
        navigator.openNowPlaying(showLyrics = true)

        assertTrue(navigator.isNowPlayingOpen)
        assertTrue(navigator.consumeLyricsRequest())
        assertFalse(navigator.consumeLyricsRequest())
    }
}
