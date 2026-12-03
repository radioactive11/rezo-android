package com.radioactive11.rezo.ui.search

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.ServerDate
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.ui.components.Loadable
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Which of a genre page's play buttons is waiting for songs to load: Play, Shuffle, or an album's.
@Immutable
sealed interface GenreLoad {
    data object Top : GenreLoad
    data object Shuffle : GenreLoad
    data class Album(val id: String) : GenreLoad
}

// A genre page, as plain values.
@Immutable
data class GenreState(
    // The chart, best first (up to 50). Empty when the genre has none.
    val albums: Loadable<List<TrendingAlbum>> = Loadable.Loading,
    // When the server copied the chart from Apple.
    val refreshedAt: Instant? = null,
    // What the genre sits under ("Music", "Indian"…), once known.
    val parentName: String? = null,
    val loading: GenreLoad? = null,
    val refreshing: Boolean = false,
) {
    // What Play plays: the top 10 (or all of them, when there are fewer).
    val top: List<TrendingAlbum> get() = albums.valueOrNull.orEmpty().take(TOP_LENGTH)

    companion object {
        const val TOP_LENGTH = 10
    }
}

/**
 * A genre's chart, and playing from it (genre handoff, "Play rules"; the iPhone app's GenreModel):
 * Play runs the top 10 albums in order from #1 track 1, Shuffle mixes their songs, and an album's
 * own button plays it from track 1 with the rest of the top 10 after it. While an album from the
 * page is the one on, Play pauses and resumes it instead. The top 10's songs load as the page
 * opens, so they start at once; #11–50 load theirs when tapped (tapping again while one loads
 * cancels it).
 */
class GenreViewModel(
    private val app: Application,
    private val genreId: String,
    private val genreName: String,
) : AndroidViewModel(app) {
    private val player = AppGraph.player
    private val catalog = AppGraph.catalog

    private val _state = MutableStateFlow(GenreState(parentName = GenreDirectory.cachedParent(genreId)))
    val state: StateFlow<GenreState> = _state.asStateFlow()

    val playing: StateFlow<NowPlaying> = player.state
        .map { NowPlaying(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, NowPlaying(player.state.value))

    // The load behind the button that's waiting, so tapping it again (or another one) stops it.
    private var playJob: Job? = null

    init {
        load()
        if (_state.value.parentName == null) {
            viewModelScope.launch {
                val parent = attempt { GenreDirectory.all() }?.firstOrNull { it.id == genreId }?.parentName
                if (parent != null) _state.update { it.copy(parentName = parent) }
            }
        }
    }

    // Loads the chart. Pulling down loads it again and keeps the chart showing meanwhile; Try
    // again shows the loading state.
    fun load(again: Boolean = false) {
        if (again) _state.update { it.copy(refreshing = it.albums is Loadable.Loaded) }
        if (_state.value.albums is Loadable.Failed) _state.update { it.copy(albums = Loadable.Loading) }
        viewModelScope.launch {
            try {
                val chart = AppGraph.api.genreChart(genreId)
                val albums = chart.albums.orEmpty()
                _state.update {
                    it.copy(albums = Loadable.Loaded(albums), refreshedAt = ServerDate.parse(chart.refreshedAt), refreshing = false)
                }
                catalog.prefetchAlbums(albums.take(GenreState.TOP_LENGTH).map { it.amId })
            } catch (e: ApiError) {
                // No chart for this genre: the empty state.
                val next = if (e.status == 404) Loadable.Loaded(emptyList()) else _state.value.albums.failedUnlessLoaded()
                _state.update { it.copy(albums = next, refreshing = false) }
            }
        }
    }

    fun playTop() {
        if (fromHere()) {
            player.toggle()
            return
        }
        play(GenreLoad.Top, _state.value.top.map { it.amId }) { tracks -> player.startList(tracks, shuffled = false, from = genreName) }
    }

    fun shuffleTop() {
        play(GenreLoad.Shuffle, _state.value.top.map { it.amId }) { tracks -> player.startList(tracks, shuffled = true, from = genreName) }
    }

    fun playAlbum(album: TrendingAlbum) {
        if (album.amId == player.state.value.track?.albumId) {
            player.toggle()
            return
        }
        val rest = _state.value.top.map { it.amId }.filter { it != album.amId }
        play(GenreLoad.Album(album.amId), listOf(album.amId) + rest) { tracks -> player.play(tracks, 0, genreName) }
    }

    // Whether the song that's on comes from an album on this page.
    private fun fromHere(): Boolean {
        val albumId = player.state.value.track?.albumId ?: return false
        return _state.value.albums.valueOrNull.orEmpty().any { it.amId == albumId }
    }

    // Loads the songs of [ids] (in that order), then hands them to [start]. Tapping the same button
    // again while it loads cancels; tapping another one replaces it.
    private fun play(key: GenreLoad, ids: List<String>, start: (List<Track>) -> Unit) {
        if (ids.isEmpty()) return
        val waiting = _state.value.loading
        playJob?.cancel()
        if (waiting == key) {
            _state.update { it.copy(loading = null) }
            return
        }
        _state.update { it.copy(loading = key) }
        playJob = viewModelScope.launch {
            val lists = coroutineScope { ids.map { id -> async { attempt { catalog.albumTracks(id) } } }.awaitAll() }
            _state.update { it.copy(loading = null) }
            // An album's own button needs that album.
            val missingFirst = key is GenreLoad.Album && lists.first().isNullOrEmpty()
            val tracks = lists.filterNotNull().flatten()
            if (missingFirst || tracks.isEmpty()) {
                AppGraph.notices.show(app.getString(R.string.search_cant_play))
            } else {
                start(tracks)
            }
        }
    }
}
