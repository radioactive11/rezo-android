package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.ui.home.HomeContent
import com.radioactive11.rezo.ui.home.HomeSamples
import com.radioactive11.rezo.ui.home.HomeState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The Home tab (handoff 01_home_18c) in each of its states.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    // The whole page on a very tall phone, so every section shows: #5 is playing.
    @Test
    @Config(qualifiers = "w411dp-h1500dp-normal-long-notround-any-xhdpi-keyshidden-nonav")
    fun loadedFull() = screenshots.captureScreen("home_loaded_full") {
        Home(HomeSamples.loaded, nowPlayingId = HomeSamples.chart[4].id)
    }

    // What a phone shows first: #1 is on, paused.
    @Test
    fun loaded() = screenshots.captureScreen("home_loaded") {
        Home(HomeSamples.loaded, nowPlayingId = HomeSamples.chart[0].id, isPlaying = false)
    }

    // An artist tapped: their top songs in place of Trending, the first one playing.
    @Test
    fun artistPicked() = screenshots.captureScreen("home_artist_picked") {
        Home(HomeSamples.artistPicked, nowPlayingId = HomeSamples.okomiTopSongs[0].id)
    }

    // An artist tapped while their top songs load.
    @Test
    fun artistLoading() = screenshots.captureScreen("home_artist_loading") {
        Home(HomeSamples.artistPicked.copy(topSongs = emptyMap()))
    }

    @Test
    fun newUser() = screenshots.captureScreen("home_new_user") {
        Home(HomeSamples.newUser)
    }

    @Test
    fun chartsUnavailable() = screenshots.captureScreen("home_no_charts") {
        Home(HomeSamples.newUser.copy(chart = null))
    }

    @Test
    fun loading() = screenshots.captureScreen("home_loading") {
        Home(HomeSamples.loading)
    }

    @Test
    fun error() = screenshots.captureScreen("home_error") {
        Home(HomeSamples.failed)
    }

    @Test
    @Config(qualifiers = "w411dp-h1300dp-normal-long-notround-any-xhdpi-keyshidden-nonav")
    fun longNames() = screenshots.captureScreen("home_long_names") {
        Home(HomeSamples.longNames, nowPlayingId = "long3")
    }

    @Composable
    private fun Home(state: HomeState, nowPlayingId: String? = null, isPlaying: Boolean = true) {
        HomeContent(
            state = state,
            user = HomeSamples.user,
            nowPlayingId = nowPlayingId,
            isPlaying = isPlaying,
            onSelectArtist = {},
            onClearArtist = {},
            onPlay = { _, _ -> },
            onRetry = {},
            onRefresh = {},
            onLogOut = {},
        )
    }
}
