package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.lazy.rememberLazyListState
import com.radioactive11.rezo.ui.album.AlbumActions
import com.radioactive11.rezo.ui.album.AlbumContent
import com.radioactive11.rezo.ui.album.AlbumSamples
import com.radioactive11.rezo.ui.album.AlbumState
import com.radioactive11.rezo.ui.artist.PlayingNow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The album page (ui/album), in each state.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AlbumScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val album = AlbumSamples.loaded

    // The second song playing, and two songs liked.
    private val playingSecond = PlayingNow(album.entries[1].track.id, album.id, isPlaying = true)
    private val liked = setOf(album.entries[1].track.id, album.entries[4].track.id)

    @Test
    fun loaded() = screenshots.captureScreen("album_loaded") {
        AlbumContent(album, playing = playingSecond, liked = liked, actions = AlbumActions())
    }

    // Scrolled to the end: the last songs, release info and More by.
    @Test
    fun footer() = screenshots.captureScreen("album_footer") {
        AlbumContent(
            album,
            playing = playingSecond,
            liked = liked,
            actions = AlbumActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 7),
        )
    }

    @Test
    fun single() = screenshots.captureScreen("album_single") {
        AlbumContent(AlbumSamples.single, playing = PlayingNow.Nothing, liked = emptySet(), actions = AlbumActions())
    }

    @Test
    fun multiDisc() = screenshots.captureScreen("album_multi_disc") {
        scrolledToSongs(AlbumSamples.multiDisc)
    }

    @Test
    fun longTitle() = screenshots.captureScreen("album_long_title") {
        AlbumContent(AlbumSamples.longTitle, playing = PlayingNow.Nothing, liked = emptySet(), actions = AlbumActions())
    }

    @Test
    fun loading() = screenshots.captureScreen("album_loading") {
        AlbumContent(AlbumSamples.loading, playing = PlayingNow.Nothing, liked = emptySet(), actions = AlbumActions())
    }

    @Test
    fun error() = screenshots.captureScreen("album_error") {
        AlbumContent(AlbumSamples.failed, playing = PlayingNow.Nothing, liked = emptySet(), actions = AlbumActions())
    }

    // Past the cover, so every song shows (and the top bar has turned solid).
    @androidx.compose.runtime.Composable
    private fun scrolledToSongs(state: AlbumState) {
        AlbumContent(
            state,
            playing = PlayingNow(state.entries[4].track.id, state.id, isPlaying = false),
            liked = emptySet(),
            actions = AlbumActions(),
            listState = rememberLazyListState(initialFirstVisibleItemIndex = 1),
        )
    }
}
