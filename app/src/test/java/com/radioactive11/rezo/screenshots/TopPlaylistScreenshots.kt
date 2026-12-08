package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.data.model.TopPlaylist
import com.radioactive11.rezo.data.model.TrendingSong
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.search.TopPlaylistActions
import com.radioactive11.rezo.ui.search.TopPlaylistContent
import com.radioactive11.rezo.ui.search.TopPlaylistPhase
import com.radioactive11.rezo.ui.search.TopPlaylistState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// A top playlist from Explore: loaded (one song playing, one liked), empty, loading, gone from the
// charts, and failed.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopPlaylistScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val songs = listOf(
        "Glass Hours" to "Nova Reyes",
        "Saltwater Letters" to "Okomi",
        "Low Tide" to "J. Mercer",
        "Paper Moons" to "ALIA",
        "Night Tram Home" to "Night Tram",
        "Velvet Static" to "Della Mars",
        "Sundial" to "Luz Arena",
    ).mapIndexed { i, (name, artist) ->
        TrendingSong(amId = "t$i", name = name, artistName = artist, image = "https://example.com/t$i.jpg", durationMs = 180_000 + i * 17_000)
    }

    private val playlist = TopPlaylist(
        amId = "pl.top",
        name = "Today’s Hits",
        curatorName = "Apple Music",
        description = "The biggest songs in the world right now. Updated every Friday, with the new releases everyone is talking about.",
        image = "https://example.com/cover.jpg",
        tracks = songs,
    )

    @Test
    fun loaded() = screenshots.captureScreen("top_playlist_loaded") {
        Page(TopPlaylistState(TopPlaylistPhase.LOADED, playlist, songs.map { it.toTrack() }), playing = "t1", liked = setOf("t3"))
    }

    @Test
    fun empty() = screenshots.captureScreen("top_playlist_empty") {
        Page(TopPlaylistState(TopPlaylistPhase.LOADED, playlist.copy(tracks = null, description = null, curatorName = null)))
    }

    @Test
    fun loading() = screenshots.captureScreen("top_playlist_loading") { Page(TopPlaylistState()) }

    @Test
    fun gone() = screenshots.captureScreen("top_playlist_gone") { Page(TopPlaylistState(TopPlaylistPhase.MISSING)) }

    @Test
    fun failed() = screenshots.captureScreen("top_playlist_failed") { Page(TopPlaylistState(TopPlaylistPhase.FAILED)) }

    @Composable
    private fun Page(state: TopPlaylistState, playing: String? = null, liked: Set<String> = emptySet()) {
        TopPlaylistContent(
            state = state,
            title = state.playlist?.name ?: "Today’s Hits",
            nowPlayingId = playing,
            isPlaying = true,
            shuffleOn = false,
            liked = liked,
            actions = TopPlaylistActions(onSongMenu = {}),
        )
    }
}
