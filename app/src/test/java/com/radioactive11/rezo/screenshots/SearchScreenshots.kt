package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH
import com.github.takahirom.roborazzi.captureRoboImage
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.search.AllGenresContent
import com.radioactive11.rezo.ui.search.AllGenresState
import com.radioactive11.rezo.ui.search.ExploreActions
import com.radioactive11.rezo.ui.search.ExploreState
import com.radioactive11.rezo.ui.search.GenreActions
import com.radioactive11.rezo.ui.search.GenreContent
import com.radioactive11.rezo.ui.search.GenreDirectory
import com.radioactive11.rezo.ui.search.GenreLoad
import com.radioactive11.rezo.ui.search.GenreState
import com.radioactive11.rezo.ui.search.NowPlaying
import com.radioactive11.rezo.ui.search.SearchActions
import com.radioactive11.rezo.ui.search.SearchContent
import com.radioactive11.rezo.ui.search.SearchResults
import com.radioactive11.rezo.ui.search.SearchSamples
import com.radioactive11.rezo.ui.search.SearchState
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.theme.RezoTheme
import java.time.Duration
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

// The Search tab: the Explore feed, the search layer (Recent, results, nothing found, failed), a
// genre's page in its states, and All genres.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    // MARK: Explore and search

    @Test
    fun feedLoaded() = screenshots.captureScreen("search_feed_loaded") {
        Search(SearchSamples.explore, playing = NowPlaying(trackId = "s2", albumId = "a12", isPlaying = true))
    }

    @Test
    fun feedLoading() = screenshots.captureScreen("search_feed_loading") {
        Search(ExploreState())
    }

    @Test
    fun feedFailed() = screenshots.captureScreen("search_feed_failed") {
        Search(ExploreState(trending = Loadable.Failed, genres = Loadable.Failed))
    }

    @Test
    fun recents() = screenshots.captureScreen("search_recents") {
        Search(SearchSamples.explore, SearchState(recents = SearchSamples.recents), expanded = true)
    }

    @Test
    fun recentsEmpty() = screenshots.captureScreen("search_recents_empty") {
        Search(SearchSamples.explore, SearchState(), expanded = true)
    }

    @Test
    fun results() = screenshots.captureScreen("search_results") {
        Search(
            SearchSamples.explore,
            SearchState(results = SearchSamples.results, recents = SearchSamples.recents),
            query = "nova",
            expanded = true,
            playing = NowPlaying(trackId = "r2", albumId = "album-r2", isPlaying = true),
        )
    }

    @Test
    fun resultsLoading() = screenshots.captureScreen("search_results_loading") {
        Search(SearchSamples.explore, SearchState(), query = "nova", expanded = true)
    }

    @Test
    fun noResults() = screenshots.captureScreen("search_no_results") {
        val nothing = SearchResults("zzqx", songs = emptyList(), artists = emptyList(), albums = emptyList())
        Search(SearchSamples.explore, SearchState(results = nothing), query = "zzqx", expanded = true)
    }

    @Test
    fun searchFailed() = screenshots.captureScreen("search_failed") {
        val failed = SearchResults("nova", songs = emptyList(), artists = emptyList(), albums = emptyList(), failed = true)
        Search(SearchSamples.explore, SearchState(results = failed), query = "nova", expanded = true)
    }

    // Tapping the bar opens the search layer in the page (Recent, with the field focused), and
    // Android's back closes it again.
    @Test
    fun tappingTheBarOpensSearch() {
        val compose = screenshots.compose
        val placeholder = RuntimeEnvironment.getApplication().getString(R.string.search_placeholder)
        val recent = RuntimeEnvironment.getApplication().getString(R.string.search_recent)
        compose.setContent {
            Frame { Search(SearchSamples.explore, SearchState(recents = SearchSamples.recents)) }
        }
        compose.onNodeWithText(recent).assertDoesNotExist()

        compose.onNodeWithText(placeholder).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(recent).assertIsDisplayed()
        compose.onRoot().captureRoboImage("$DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH/search_opened.png")

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText(recent).assertDoesNotExist()
    }

    // MARK: A genre's page

    @Test
    fun genreLoaded() = screenshots.captureScreen("genre_loaded") {
        Genre("14", "Pop", GenreState(Loadable.Loaded(SearchSamples.chart("Pop")), twoHoursAgo(), "Music"),
            playing = NowPlaying(trackId = "x", albumId = "Pop-2", isPlaying = true))
    }

    @Test
    fun genreRows() = screenshots.captureScreen("genre_rows") {
        Genre("14", "Pop", GenreState(Loadable.Loaded(SearchSamples.chart("Pop")), twoHoursAgo(), "Music", loading = GenreLoad.Album("Pop-12")),
            playing = NowPlaying(trackId = "x", albumId = "Pop-11", isPlaying = false), firstItem = 3)
    }

    @Test
    fun genreLoading() = screenshots.captureScreen("genre_loading") {
        Genre("18", "Hip-Hop/Rap", GenreState(parentName = "Music"))
    }

    @Test
    fun genreEmpty() = screenshots.captureScreen("genre_empty") {
        Genre("8", "Christmas", GenreState(Loadable.Loaded(emptyList()), parentName = "Music"))
    }

    @Test
    fun genreError() = screenshots.captureScreen("genre_error") {
        Genre("11", "Jazz", GenreState(Loadable.Failed, parentName = "Music"))
    }

    @Test
    fun genreLongName() = screenshots.captureScreen("genre_long_name") {
        Genre("1267", "Devotional & Spiritual", GenreState(Loadable.Loaded(SearchSamples.chart("Bollywood", count = 14)), twoHoursAgo(), "Indian"))
    }

    // MARK: All genres

    @Test
    fun allGenres() = screenshots.captureScreen("all_genres") {
        AllGenresContent(
            state = AllGenresState(Loadable.Loaded(GenreDirectory.group(SearchSamples.genres))),
            onBack = {},
            onGenre = {},
            onRetry = {},
            onRefresh = {},
        )
    }

    @Test
    fun allGenresLoading() = screenshots.captureScreen("all_genres_loading") {
        AllGenresContent(state = AllGenresState(), onBack = {}, onGenre = {}, onRetry = {}, onRefresh = {})
    }

    // MARK: Helpers

    private val now = Instant.parse("2026-12-03T12:00:00Z")

    private fun twoHoursAgo() = now - Duration.ofHours(2)

    // What ScreenshotRule draws in, for the test above, which taps before it captures.
    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            RezoTheme {
                PreviewArtwork {
                    CompositionLocalProvider(LocalNavigator provides remember { Navigator() }, LocalToaster provides remember { Toaster() }) {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                    }
                }
            }
        }
    }

    @Composable
    private fun Search(
        explore: ExploreState,
        search: SearchState = SearchState(),
        query: String = "",
        expanded: Boolean = false,
        playing: NowPlaying = NowPlaying(),
    ) {
        SearchContent(
            explore = explore,
            search = search,
            query = remember { TextFieldState(query) },
            searchBar = rememberSearchBarState(if (expanded) SearchBarValue.Expanded else SearchBarValue.Collapsed),
            playing = playing,
            exploreActions = ExploreActions(),
            searchActions = SearchActions(),
            onSubmit = {},
            onRefresh = {},
        )
    }

    @Composable
    private fun Genre(id: String, name: String, state: GenreState, playing: NowPlaying = NowPlaying(), firstItem: Int = 0) {
        GenreContent(
            genreId = id,
            name = name,
            imageUrl = "https://example.com/art/$name-0.jpg",
            state = state,
            playing = playing,
            actions = GenreActions(),
            list = rememberLazyListState(initialFirstVisibleItemIndex = firstItem),
            now = now,
        )
    }
}
