package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.lazy.rememberLazyListState
import com.radioactive11.rezo.ui.artist.ArtistActions
import com.radioactive11.rezo.ui.artist.ArtistContent
import com.radioactive11.rezo.ui.artist.ArtistSamples
import com.radioactive11.rezo.ui.artist.DiscographyActions
import com.radioactive11.rezo.ui.artist.DiscographyContent
import com.radioactive11.rezo.ui.artist.DiscographyFilter
import com.radioactive11.rezo.ui.artist.DiscographyState
import com.radioactive11.rezo.ui.artist.PlayingNow
import com.radioactive11.rezo.ui.components.Loadable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The artist page and their discography (ui/artist), in each state.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtistScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    // The second top song is playing.
    private val playingSecond = PlayingNow(ArtistSamples.topSongs[1].id, ArtistSamples.topSongs[1].albumId, isPlaying = true)

    @Test
    fun loaded() = screenshots.captureScreen("artist_loaded") {
        ArtistContent(ArtistSamples.loaded, following = false, playing = PlayingNow.Nothing, actions = ArtistActions())
    }

    // Scrolled to Popular: the playing song, the latest release card and Discography.
    @Test
    fun loadedSections() = screenshots.captureScreen("artist_loaded_sections") {
        ArtistContent(
            ArtistSamples.loaded,
            following = true,
            playing = playingSecond,
            actions = ArtistActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 1),
        )
    }

    // Further down: Discography, About and Fans also like.
    @Test
    fun loadedAbout() = screenshots.captureScreen("artist_loaded_about") {
        ArtistContent(
            ArtistSamples.loaded,
            following = true,
            playing = playingSecond,
            actions = ArtistActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 9),
        )
    }

    // Followed, and one of their songs playing: Following and Pause in the hero.
    @Test
    fun followingAndPlaying() = screenshots.captureScreen("artist_following_playing") {
        ArtistContent(ArtistSamples.loaded, following = true, playing = playingSecond, actions = ArtistActions())
    }

    @Test
    fun loading() = screenshots.captureScreen("artist_loading") {
        ArtistContent(ArtistSamples.loading, following = false, playing = PlayingNow.Nothing, actions = ArtistActions())
    }

    // Loading, scrolled down a little to see the placeholders.
    @Test
    fun loadingSections() = screenshots.captureScreen("artist_loading_sections") {
        ArtistContent(
            ArtistSamples.loading.copy(releases = Loadable.Loaded(ArtistSamples.releases)),
            following = false,
            playing = PlayingNow.Nothing,
            actions = ArtistActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 1),
        )
    }

    @Test
    fun error() = screenshots.captureScreen("artist_error") {
        ArtistContent(ArtistSamples.failed, following = false, playing = PlayingNow.Nothing, actions = ArtistActions())
    }

    // A new artist with almost nothing: no photo, top songs, bio or similar artists.
    @Test
    fun sparse() = screenshots.captureScreen("artist_sparse") {
        ArtistContent(ArtistSamples.sparse, following = false, playing = PlayingNow.Nothing, actions = ArtistActions())
    }

    @Test
    fun sparseScrolled() = screenshots.captureScreen("artist_sparse_scrolled") {
        ArtistContent(
            ArtistSamples.sparse,
            following = false,
            playing = PlayingNow.Nothing,
            actions = ArtistActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 0, initialFirstVisibleItemScrollOffset = 1200),
        )
    }

    @Test
    fun discography() = screenshots.captureScreen("artist_discography") {
        DiscographyContent(
            state = DiscographyState("okomi", "Okomi", Loadable.Loaded(ArtistSamples.releases)),
            filter = DiscographyFilter.ALL,
            onFilter = {},
            actions = DiscographyActions(),
        )
    }

    @Test
    fun discographySingles() = screenshots.captureScreen("artist_discography_singles") {
        DiscographyContent(
            state = DiscographyState("okomi", "Okomi", Loadable.Loaded(ArtistSamples.releases)),
            filter = DiscographyFilter.SINGLES,
            onFilter = {},
            actions = DiscographyActions(),
        )
    }

    @Test
    fun discographyLoading() = screenshots.captureScreen("artist_discography_loading") {
        DiscographyContent(
            state = DiscographyState("okomi", "Okomi"),
            filter = DiscographyFilter.ALL,
            onFilter = {},
            actions = DiscographyActions(),
        )
    }

    // An artist whose first release is still to come.
    @Test
    fun discographyEmpty() = screenshots.captureScreen("artist_discography_empty") {
        DiscographyContent(
            state = DiscographyState("new", "The Midnight Harbour Collective", Loadable.Loaded(emptyList())),
            filter = DiscographyFilter.ALL,
            onFilter = {},
            actions = DiscographyActions(),
        )
    }
}
