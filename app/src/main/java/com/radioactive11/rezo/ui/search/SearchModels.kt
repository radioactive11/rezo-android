package com.radioactive11.rezo.ui.search

import androidx.compose.runtime.Immutable
import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.Trending
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.player.PlaybackStatus
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.ui.components.Loadable

// What the Search tab's screens show, as plain values (no network, no ViewModels), so previews and
// screenshot tests can draw them with sample data.

// The song that's on, as lists mark it: its row (by song id), or its album's card (by album id).
// A song that's starting or buffering counts as playing, so a Pause button doesn't flash "Resume"
// while it gets going.
@Immutable
data class NowPlaying(val trackId: String? = null, val albumId: String? = null, val isPlaying: Boolean = false) {
    constructor(state: PlayerState) : this(
        trackId = state.track?.id,
        albumId = state.track?.albumId,
        isPlaying = state.status == PlaybackStatus.PLAYING || state.status == PlaybackStatus.LOADING,
    )
}

// The Explore feed: Apple's charts (top playlists, top songs, top albums) and the genres.
@Immutable
data class ExploreState(
    val trending: Loadable<Trending> = Loadable.Loading,
    val genres: Loadable<List<Genre>> = Loadable.Loading,
    // Pulled down to refresh, and the new copy hasn't arrived yet.
    val refreshing: Boolean = false,
)

// What a search found (the iPhone app's SearchModel.Results).
@Immutable
data class SearchResults(
    // The query these results are for.
    val query: String,
    val songs: List<Track>,
    val artists: List<Artist>,
    val albums: List<AlbumResult>,
    // Every search request failed.
    val failed: Boolean = false,
) {
    val isEmpty: Boolean get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty()

    // How many things it found, for TalkBack ("12 results").
    val count: Int get() = songs.size.coerceAtMost(SONGS_SHOWN) + artists.size.coerceAtMost(RAIL_SHOWN) +
        albums.size.coerceAtMost(RAIL_SHOWN)

    /**
     * The best match, shown first. The server doesn't rank across types, so (as the iPhone app and
     * rezo-web do): an artist named exactly the query, else one whose name starts with it; else an
     * album, then a song, whose title starts with it; else the first artist, album or song, in
     * Apple's order.
     */
    val top: TopResult? by lazy {
        val query = query.lowercase()
        fun same(text: String) = text.lowercase() == query
        fun starts(text: String) = text.lowercase().startsWith(query)
        val artist = artists.firstOrNull { same(it.title) } ?: artists.firstOrNull { starts(it.title) }
        val album = albums.firstOrNull { starts(it.title) }
        val songIndex = songs.indexOfFirst { starts(it.title) }
        when {
            artist != null -> TopResult.ArtistMatch(artist)
            album != null -> TopResult.AlbumMatch(album)
            songIndex >= 0 -> TopResult.SongMatch(songs[songIndex], songIndex)
            artists.isNotEmpty() -> TopResult.ArtistMatch(artists.first())
            albums.isNotEmpty() -> TopResult.AlbumMatch(albums.first())
            songs.isNotEmpty() -> TopResult.SongMatch(songs.first(), 0)
            else -> null
        }
    }

    companion object {
        // Songs listed under "Songs", and artists or albums in each rail (the iPhone app's numbers).
        const val SONGS_SHOWN = 4
        const val RAIL_SHOWN = 8
    }
}

// The result shown first, in its own card.
@Immutable
sealed interface TopResult {
    data class ArtistMatch(val artist: Artist) : TopResult
    data class AlbumMatch(val album: AlbumResult) : TopResult

    // [index] is the song's place in the results' songs.
    data class SongMatch(val track: Track, val index: Int) : TopResult
}

// The search layer: the latest results (for the query typed, or an earlier one while the next
// ones load) and Recent.
@Immutable
data class SearchState(
    // Null until the first results arrive.
    val results: SearchResults? = null,
    val recents: List<RecentSearches.Item> = emptyList(),
)
