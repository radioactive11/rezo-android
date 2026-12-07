package com.radioactive11.rezo.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.catalog.Catalog
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.RankedSong
import com.radioactive11.rezo.data.model.TopSong
import com.radioactive11.rezo.data.model.TrendingSong
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.components.Loadable
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Whether Home has a page to show yet.
enum class HomePhase {
    LOADING,
    LOADED,

    // Your artists couldn't load, so there's no page to show.
    FAILED,
}

// What the songs section shows.
sealed interface HomeSongs {
    data object Loading : HomeSongs
    data class Ready(val songs: List<RankedSong>) : HomeSongs
    data class Message(@StringRes val text: Int) : HomeSongs
}

/**
 * Everything Home shows (the iPhone app's HomeModel): the artists you follow, the chart and the
 * genres. Tapping an artist swaps Trending for their own top songs (loaded once per artist);
 * tapping them again goes back.
 */
data class HomeState(
    val phase: HomePhase = HomePhase.LOADING,
    // Newest follow first, each artist once.
    val artists: List<Artist> = emptyList(),
    // The chart's top songs, down to #10. Null when the chart couldn't load.
    val chart: List<RankedSong>? = null,
    // "Top 100: Global", when the server names the chart.
    val chartName: String? = null,
    // Null when the genres couldn't load (the section is left out).
    val genres: List<Genre>? = null,
    val selectedArtist: Artist? = null,
    // Each tapped artist's top songs, by artist id.
    val topSongs: Map<String, Loadable<List<RankedSong>>> = emptyMap(),
    // The moving covers of the big cards' albums, by album id (looked up for the cards only).
    val motion: Map<String, Catalog.MotionCovers> = emptyMap(),
    // Pull to refresh is spinning.
    val refreshing: Boolean = false,
) {
    // Genres with a chart get a tile (that leaves out "Music", the whole catalogue).
    val genreTiles: List<Genre> get() = genres.orEmpty().filter { !it.image.isNullOrEmpty() }

    // What the songs section shows for [artistId] (null: Trending). Takes the id so the list that's
    // fading out can still be drawn while the new one fades in.
    fun songs(artistId: String?): HomeSongs {
        if (artistId != null) {
            return when (val found = topSongs[artistId]) {
                null, Loadable.Loading -> HomeSongs.Loading
                Loadable.Failed -> HomeSongs.Message(R.string.home_top_songs_unavailable)
                is Loadable.Loaded ->
                    if (found.value.isEmpty()) HomeSongs.Message(R.string.home_no_songs) else HomeSongs.Ready(found.value)
            }
        }
        val chart = chart ?: return HomeSongs.Message(R.string.home_charts_unavailable)
        return if (chart.isEmpty()) HomeSongs.Message(R.string.home_no_songs) else HomeSongs.Ready(chart)
    }

    companion object {
        // Big cards for the top of the list, then rows down to #10 (from the design).
        const val CARD_COUNT = 3
        const val LIST_END = 10
    }
}

// Loads Home through AppGraph and holds what it shows. Your artists come from the library, so an
// artist followed on their page shows here straight away.
class HomeViewModel : ViewModel() {
    private val api = AppGraph.api
    private val library = AppGraph.library

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        viewModelScope.launch {
            library.state.map { it.artists }.distinctUntilChanged().collect { artists ->
                // am_id is the key, so drop repeats.
                _state.update { it.copy(artists = artists.distinctBy(Artist::amId)) }
            }
        }
        // The library starts loading at sign-in, so the first time only waits for it (unless that
        // load already failed).
        loading = viewModelScope.launch { load(reloadLibrary = library.state.value.phase == LibraryPhase.FAILED) }
    }

    // "Try again" after Home didn't load.
    fun retry() {
        if (loading?.isActive == true) return
        _state.update { it.copy(phase = HomePhase.LOADING) }
        loading = viewModelScope.launch { load(reloadLibrary = true) }
    }

    // Pull to refresh: your artists, the chart and the genres again.
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            try {
                load(reloadLibrary = true)
            } finally {
                _state.update { it.copy(refreshing = false) }
            }
        }
    }

    fun select(artist: Artist) {
        val state = _state.value
        if (state.selectedArtist?.id == artist.id) {
            clearSelection()
            return
        }
        _state.update { it.copy(selectedArtist = artist) }
        when (state.topSongs[artist.id]) {
            Loadable.Loading, is Loadable.Loaded -> return
            // Tried again each time the artist is tapped.
            Loadable.Failed, null -> Unit
        }

        setTopSongs(artist.id, Loadable.Loading)
        viewModelScope.launch {
            val found = try {
                api.artistTopSongs(artist.amId)
            } catch (_: ApiError) {
                return@launch setTopSongs(artist.id, Loadable.Failed)
            }
            val songs = rankTopSongs(found, artist.amId)
            setTopSongs(artist.id, Loadable.Loaded(songs))
            loadMotion(songs)
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedArtist = null) }
    }

    // Loads (or reloads) the page. A failed reload keeps what's already showing.
    private suspend fun load(reloadLibrary: Boolean) = coroutineScope {
        val charts = async { orNull { api.trending() } }
        val allGenres = async { orNull { api.genres() } }
        if (reloadLibrary) {
            library.load()
        } else {
            library.state.first { it.phase != LibraryPhase.LOADING }
        }
        val trending = charts.await()
        val genres = allGenres.await()

        _state.update { state ->
            if (library.state.value.phase == LibraryPhase.FAILED) {
                // The library keeps what it had when a reload fails, so this only happens before
                // Home has ever loaded.
                state.copy(phase = if (state.phase == HomePhase.LOADED) HomePhase.LOADED else HomePhase.FAILED)
            } else {
                // The page still works without the chart or the genres.
                state.copy(
                    phase = HomePhase.LOADED,
                    // An empty chart can arrive as null.
                    chart = if (trending != null) rankChart(trending.songs.orEmpty()) else state.chart,
                    chartName = if (trending != null) trending.songsChartName?.ifEmpty { null } else state.chartName,
                    genres = genres ?: state.genres,
                )
            }
        }
        _state.value.chart?.let(::loadMotion)
    }

    // Looks up the moving covers of the big cards' albums, each once. An album without them (or
    // whose look-up failed) just shows its still cover.
    private fun loadMotion(songs: List<RankedSong>) {
        val albumIds = songs.take(HomeState.CARD_COUNT).mapNotNull { it.track.albumId }.distinct()
        for (albumId in albumIds) {
            if (albumId in _state.value.motion) continue
            viewModelScope.launch {
                val covers = AppGraph.catalog.motionCovers(albumId) ?: return@launch
                if (covers.square != null || covers.tall != null) {
                    _state.update { it.copy(motion = it.motion + (albumId to covers)) }
                }
            }
        }
    }

    private fun setTopSongs(artistId: String, value: Loadable<List<RankedSong>>) {
        _state.update { it.copy(topSongs = it.topSongs + (artistId to value)) }
    }

    private suspend fun <T> orNull(block: suspend () -> T): T? = try {
        block()
    } catch (_: ApiError) {
        null
    }
}

// The chart down to #10, each song once (the list can't show a song twice).
internal fun rankChart(songs: List<TrendingSong>): List<RankedSong> =
    songs.distinctBy(TrendingSong::amId).take(HomeState.LIST_END).mapIndexed { i, song ->
        RankedSong(song.toTrack(), rank = i + 1)
    }

// An artist's top songs down to #10, each once.
internal fun rankTopSongs(songs: List<TopSong>, artistId: String): List<RankedSong> =
    songs.distinctBy(TopSong::amId).take(HomeState.LIST_END).mapIndexed { i, song ->
        RankedSong(song.toTrack(artistId), rank = i + 1)
    }
