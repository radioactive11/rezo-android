package com.radioactive11.rezo.ui.search

import android.app.Application
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.ui.components.Loadable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Search tab's first page (the iPhone app's ExploreModel, SearchModel and RecentSearches
 * together): Explore's charts and genres, live search as you type, and Recent.
 *
 * Search, as rezo-web's does it: songs, artists and albums at once, 180ms after the last
 * keystroke. Results for an earlier query stay up (dimmed) until the new ones arrive.
 */
class SearchViewModel(private val app: Application) : AndroidViewModel(app) {
    private val api = AppGraph.api
    private val player = AppGraph.player
    private val recents = AppGraph.recentSearches

    // What's typed in the search field. The field and this model share it, so the text survives
    // opening a result and coming back.
    val query = TextFieldState()

    private val _explore = MutableStateFlow(ExploreState())
    val explore: StateFlow<ExploreState> = _explore.asStateFlow()

    private val results = MutableStateFlow<SearchResults?>(null)
    val search: StateFlow<SearchState> = combine(results, recents.items) { found, recent ->
        SearchState(found, recent)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchState(recents = recents.items.value))

    val playing: StateFlow<NowPlaying> = player.state
        .map { NowPlaying(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, NowPlaying(player.state.value))

    // Goes up when Try again is tapped, to run the same search again.
    private val retries = MutableStateFlow(0)

    init {
        loadExplore(again = false)
        viewModelScope.launch {
            combine(snapshotFlow { query.text.toString().trim() }.distinctUntilChanged(), retries) { text, _ -> text }
                // A newer keystroke cancels the wait (and the search) for the one before.
                .collectLatest { text ->
                    if (text.isEmpty()) return@collectLatest
                    delay(DEBOUNCE_MILLIS)
                    results.value = find(text)
                }
        }
    }

    // MARK: Explore

    // Loads Explore's charts and genres. Pulling down loads them again; a failed refresh keeps
    // what's showing.
    fun loadExplore(again: Boolean = true) {
        if (again) _explore.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val charts = async { attempt { api.trending() } }
            val genres = async { attempt { GenreDirectory.all(refresh = again) } }
            val foundCharts = charts.await()
            val foundGenres = genres.await()
            _explore.update { now ->
                now.copy(
                    trending = foundCharts?.let { Loadable.Loaded(it) } ?: now.trending.failedUnlessLoaded(),
                    genres = foundGenres?.let { Loadable.Loaded(it) } ?: now.genres.failedUnlessLoaded(),
                    refreshing = false,
                )
            }
        }
    }

    // Try again after Explore failed: shows the skeleton again while it loads.
    fun retryExplore() {
        _explore.value = ExploreState()
        loadExplore(again = true)
    }

    // A song in the songs chart (its play button starts from #1 with the whole chart queued, or
    // pauses / resumes it while one of its songs is on).
    fun playSongsChart(songs: List<Track>, index: Int?, name: String) {
        val fromHere = songs.any { it.id == player.state.value.track?.id }
        when {
            index != null -> player.play(songs, index, name)
            fromHere -> player.toggle()
            else -> player.play(songs, 0, name)
        }
    }

    // The albums chart's play button: #1 from its first song (or pause / resume while it's on).
    fun playAlbumsChart(top: TrendingAlbum) {
        if (player.state.value.track?.albumId == top.amId) {
            player.toggle()
            return
        }
        playAlbum(top.amId, top.name)
    }

    // MARK: Search

    // Search on the keyboard: the query goes into Recent.
    fun submit() {
        val text = query.text.toString().trim()
        if (text.isNotEmpty()) recents.add(RecentSearches.Item.Query(text))
    }

    fun retrySearch() = retries.update { it + 1 }

    // A search from Recent runs again.
    fun searchAgain(text: String) {
        query.edit { replace(0, length, text) }
    }

    fun removeRecent(item: RecentSearches.Item) = recents.remove(item)

    fun clearRecents() = recents.clear()

    // A song from Recent plays on its own (or pauses / resumes if it's the one that's on).
    fun playRecent(item: RecentSearches.Item.Song) {
        recents.add(item)
        player.play(listOf(item.track), 0, app.getString(R.string.search_playing_from))
    }

    // Opening a result puts it first in Recent.
    fun openedArtist(artist: Artist) {
        recents.add(RecentSearches.Item.Artist(RecentSearches.Opened(artist.amId, artist.title, app.getString(R.string.search_artist), artist.image)))
    }

    fun openedAlbum(album: AlbumResult) {
        recents.add(RecentSearches.Item.Album(RecentSearches.Opened(album.amId, album.title, albumSubtitle(album), album.image)))
    }

    // A song found plays on its own, with autoplay's similar songs after it, as on rezo-web (or
    // pauses / resumes if it's the one that's on).
    fun playSong(track: Track) {
        val subtitle = app.getString(R.string.search_song_subtitle, track.artist)
        recents.add(RecentSearches.Item.Song(RecentSearches.Opened(track.id, track.title, subtitle, track.image), track))
        player.play(listOf(track), 0, app.getString(R.string.search_playing_from))
    }

    // The top result's play button: the artist's top songs, the album from track 1, or the song.
    fun playTop(top: TopResult) {
        when (top) {
            is TopResult.SongMatch -> playSong(top.track)
            is TopResult.AlbumMatch -> playAlbum(top.album.amId, top.album.title)
            is TopResult.ArtistMatch -> viewModelScope.launch {
                val artist = top.artist
                val songs = attempt { api.artistTopSongs(artist.amId) }
                val tracks = songs.orEmpty().map { it.toTrack(artist.amId) }
                when {
                    songs == null -> notice(app.getString(R.string.search_cant_play))
                    tracks.isEmpty() -> notice(app.getString(R.string.search_no_artist_songs, artist.title))
                    else -> player.play(tracks, 0, app.getString(R.string.search_top_songs_from, artist.title))
                }
            }
        }
    }

    // "Album · Okomi", or "Album" when the artist isn't known.
    fun albumSubtitle(album: AlbumResult): String =
        album.artistName?.let { app.getString(R.string.search_album_subtitle, it) } ?: app.getString(R.string.search_album)

    // MARK: Helpers

    // Plays an album from its first song (its songs are kept for the session).
    private fun playAlbum(id: String, title: String) {
        viewModelScope.launch {
            val tracks = attempt { AppGraph.catalog.albumTracks(id) }
            when {
                tracks == null -> notice(app.getString(R.string.search_cant_play))
                tracks.isEmpty() -> notice(app.getString(R.string.search_album_unplayable, Release.plainTitle(title)))
                else -> player.play(tracks, 0, Release.plainTitle(title))
            }
        }
    }

    // Songs, artists and albums for [text] at once. Each list is empty when the server sent none,
    // and missing when its request failed; the results fail only when all three did.
    private suspend fun find(text: String): SearchResults = coroutineScope {
        val songs = async { attempt { api.searchSongs(text) } }
        val artists = async { attempt { api.searchArtists(text) } }
        val albums = async { attempt { api.searchAlbums(text) } }
        val foundSongs = songs.await()
        val foundArtists = artists.await()
        val foundAlbums = albums.await()
        SearchResults(
            query = text,
            songs = foundSongs.orEmpty().map { it.toTrack() },
            // The same artist can come back twice.
            artists = foundArtists.orEmpty().distinctBy { it.amId },
            albums = foundAlbums.orEmpty(),
            failed = foundSongs == null && foundArtists == null && foundAlbums == null,
        )
    }

    private fun notice(text: String) = AppGraph.notices.show(text)

    private companion object {
        const val DEBOUNCE_MILLIS = 180L
    }
}

// Runs [block], or gives null when the server call fails.
internal suspend fun <T> attempt(block: suspend () -> T): T? = try {
    block()
} catch (_: ApiError) {
    null
}

// A section that failed to load again: still what it was if it had loaded, otherwise Failed.
internal fun <T> Loadable<T>.failedUnlessLoaded(): Loadable<T> = if (this is Loadable.Loaded) this else Loadable.Failed
