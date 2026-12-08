package com.radioactive11.rezo.ui.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.TopPlaylist
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.toTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Where a top playlist's page is: loading, showing it, gone from the charts, or failed.
enum class TopPlaylistPhase { LOADING, LOADED, MISSING, FAILED }

// A top playlist's page, as plain values.
@Immutable
data class TopPlaylistState(
    val phase: TopPlaylistPhase = TopPlaylistPhase.LOADING,
    val playlist: TopPlaylist? = null,
    // Its songs, ready to play, in playlist order.
    val songs: List<Track> = emptyList(),
    val refreshing: Boolean = false,
) {
    // All the songs' lengths added up, for "49 songs · 2 hr 29 min".
    val totalMillis: Long get() = songs.sumOf { ((it.durationSec ?: 0.0) * 1000).toLong() }
}

/**
 * One of Apple's top playlists (GET /api/v1/trending/playlists), as rezo-web's TopPlaylistScreen
 * loads it. The songs' hearts are looked up once it loads. A 404 or 400 means it has dropped off
 * the chart (the backend copies the charts every 6 hours).
 */
class TopPlaylistViewModel(private val amId: String) : ViewModel() {
    private val _state = MutableStateFlow(TopPlaylistState())
    val state: StateFlow<TopPlaylistState> = _state.asStateFlow()

    init {
        load()
    }

    // Loads the playlist. Pulling down ([again]) loads it again and keeps it showing meanwhile;
    // Try again shows the loading state.
    fun load(again: Boolean = false) {
        _state.update {
            when {
                it.phase == TopPlaylistPhase.LOADED -> it.copy(refreshing = again)
                else -> it.copy(phase = TopPlaylistPhase.LOADING)
            }
        }
        viewModelScope.launch {
            try {
                val playlist = AppGraph.api.topPlaylist(amId)
                val songs = playlist.tracks.orEmpty().map { it.toTrack() }
                _state.update { it.copy(phase = TopPlaylistPhase.LOADED, playlist = playlist, songs = songs, refreshing = false) }
                AppGraph.likes.load(songs.map { it.id })
            } catch (e: ApiError) {
                _state.update { now ->
                    val phase = when {
                        e.status == 404 || e.status == 400 -> TopPlaylistPhase.MISSING
                        // A failed refresh keeps what's showing.
                        now.phase == TopPlaylistPhase.LOADED -> TopPlaylistPhase.LOADED
                        else -> TopPlaylistPhase.FAILED
                    }
                    now.copy(phase = phase, refreshing = false)
                }
            }
        }
    }
}
