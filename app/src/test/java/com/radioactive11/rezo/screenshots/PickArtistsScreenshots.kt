package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.ui.home.FollowingContent
import com.radioactive11.rezo.ui.home.HomeSamples
import com.radioactive11.rezo.ui.home.PickArtistsContent
import com.radioactive11.rezo.ui.home.PickArtistsState
import com.radioactive11.rezo.ui.home.PickCell
import com.radioactive11.rezo.ui.home.PickSearch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// Following (Your artists' "See all") and Pick artists, in each of their states.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PickArtistsScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun following() = screenshots.captureScreen("following") { Following(HomeSamples.loaded.artists) }

    @Test
    fun followingNobody() = screenshots.captureScreen("following_nobody") { Following(emptyList()) }

    @Test
    fun followingLoading() = screenshots.captureScreen("following_loading") { Following(emptyList(), LibraryPhase.LOADING) }

    @Test
    fun followingFailed() = screenshots.captureScreen("following_failed") { Following(emptyList(), LibraryPhase.FAILED) }

    // Nothing picked yet.
    @Test
    fun start() = screenshots.captureScreen("pick_artists_start") { Pick(PickArtistsState()) }

    // Two picked: the first one's suggestions in, "Like …" under them; the second one's loading.
    @Test
    fun picking() = screenshots.captureScreen("pick_artists_picking") {
        val start = PickArtistsState()
        val first = start.grid[0].key
        val second = start.grid[1].key
        val suggested = listOf(
            Artist("s1", "Nova Reyes", genreNames = listOf("Pop")),
            Artist("s2", "Okomi", genreNames = listOf("R&B/Soul")),
            Artist("s3", "Luz Arena"),
        )
        Pick(
            start.copy(
                known = start.known + suggested.associateBy { it.amId },
                grid = listOf(start.grid[0]) + suggested.map { PickCell.Artist(it.amId) } + start.grid[1] +
                    List(3) { PickCell.Loading("loading-2-$it") } + start.grid.drop(2),
                picked = listOf(first, second),
                suggestedFrom = suggested.associate { it.amId to start.known.getValue(first).title },
            ),
        )
    }

    // Six picked: Continue is on.
    @Test
    fun ready() = screenshots.captureScreen("pick_artists_ready") {
        val start = PickArtistsState()
        Pick(start.copy(picked = start.grid.take(6).map { it.key }))
    }

    // Saving failed: why, in red, in the tray.
    @Test
    fun saveFailed() = screenshots.captureScreen("pick_artists_save_failed") {
        val start = PickArtistsState()
        Pick(start.copy(picked = start.grid.take(6).map { it.key }, saveError = "We couldn’t reach Rezo. Check your connection and try again."))
    }

    @Test
    fun building() = screenshots.captureScreen("pick_artists_building") {
        val start = PickArtistsState()
        val picks = start.grid.take(7).map { start.known.getValue(it.key) }
        Pick(start.copy(picked = picks.map { it.amId }, finishing = picks))
    }

    @Test
    fun buildingWithNote() = screenshots.captureScreen("pick_artists_building_note") {
        val start = PickArtistsState()
        val picks = start.grid.take(7).map { start.known.getValue(it.key) }
        Pick(start.copy(picked = picks.map { it.amId }, finishing = picks, finishNote = "We couldn’t add Drake, SZA and 2 more. Everyone else is in."))
    }

    @Test
    fun searchResults() = screenshots.captureScreen("pick_artists_search") {
        val found = listOf(Artist("r1", "Nova Reyes", genreNames = listOf("Pop")), Artist("r2", "Nova Twins", genreNames = listOf("Rock")))
        Pick(PickArtistsState(query = "nova", search = PickSearch("nova", found)))
    }

    @Test
    fun searchNoMatch() = screenshots.captureScreen("pick_artists_search_none") {
        Pick(PickArtistsState(query = "zzqx", search = PickSearch("zzqx")))
    }

    @Test
    fun searchFailed() = screenshots.captureScreen("pick_artists_search_failed") {
        Pick(PickArtistsState(query = "nova", search = PickSearch("nova", failed = true)))
    }

    @Test
    fun searchLoading() = screenshots.captureScreen("pick_artists_search_loading") {
        Pick(PickArtistsState(query = "nova"))
    }

    @Composable
    private fun Following(artists: List<Artist>, phase: LibraryPhase = LibraryPhase.LOADED) {
        FollowingContent(
            artists = artists,
            phase = phase,
            refreshing = false,
            onBack = {},
            onArtist = {},
            onPickArtists = {},
            onRefresh = {},
        )
    }

    @Composable
    private fun Pick(state: PickArtistsState) {
        PickArtistsContent(state = state, onBack = {}, onQuery = {}, onToggle = {}, onRetrySearch = {}, onContinue = {})
    }
}
