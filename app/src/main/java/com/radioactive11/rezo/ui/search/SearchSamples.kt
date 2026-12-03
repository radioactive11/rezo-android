package com.radioactive11.rezo.ui.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.Trending
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.data.model.TrendingPlaylist
import com.radioactive11.rezo.data.model.TrendingSong
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.theme.RezoTheme

// Made-up data for the Search tab's previews and screenshot tests, from the handoff's prototypes
// (names, the long-name edge cases). Covers are drawn as gradients from the links.
internal object SearchSamples {
    private fun art(name: String) = "https://example.com/art/$name.jpg"

    val trending = Trending(
        songsChartName = "Top Songs: India",
        albumsChartName = "Top Albums: India",
        playlists = listOf(
            TrendingPlaylist("p1", "Rezo Heat", "Apple Music Pop", art("p1")),
            TrendingPlaylist("p2", "Late Night Rap", "Apple Music Hip-Hop", art("p2")),
            TrendingPlaylist("p3", "Club Pulse", "Apple Music Dance", art("p3")),
        ),
        songs = listOf(
            TrendingSong("s1", "Paper Moons", "Juno Vale", image = art("s1"), albumId = "a11"),
            TrendingSong("s2", "Static Bloom", "Okomi", image = art("s2"), albumId = "a12"),
            TrendingSong("s3", "Dollar Signs, Dimmed", "J. Mercer", image = art("s3"), albumId = "a13"),
            TrendingSong("s4", "Tatami", "ALIA", image = art("s4")),
        ),
        albums = listOf(
            TrendingAlbum("a1", "Glass Hours", "Nova Reyes", art("a1")),
            TrendingAlbum("a2", "Saltwater Letters", "Okomi", art("a2")),
            TrendingAlbum("a3", "Big Weather", "Della Mars", art("a3")),
        ),
    )

    // The real genres, parents and ids (the hues in GenreColors follow the ids), plus "Music",
    // which has no chart and so no tile.
    val genres = listOf(
        Genre("34", "Music"),
        Genre("20", "Alternative", "34", "Music", art("g-alt")),
        Genre("8", "Christmas", "34", "Music", art("g-xmas")),
        Genre("5", "Classical", "34", "Music", art("g-classical")),
        Genre("17", "Dance", "34", "Music", art("g-dance")),
        Genre("7", "Electronic", "34", "Music", art("g-electronic")),
        Genre("18", "Hip-Hop/Rap", "34", "Music", art("g-hiphop")),
        Genre("11", "Jazz", "34", "Music", art("g-jazz")),
        Genre("51", "K-Pop", "14", "Pop", art("g-kpop")),
        Genre("14", "Pop", "34", "Music", art("g-pop")),
        Genre("21", "Rock", "34", "Music", art("g-rock")),
        Genre("1263", "Bollywood", "1262", "Indian", art("g-bollywood")),
        Genre("1267", "Devotional & Spiritual", "1262", "Indian", art("g-devotional")),
        Genre("1269", "Indian Classical", "1262", "Indian", art("g-hclassical")),
        Genre("1185", "Indian Pop", "1262", "Indian", art("g-indipop")),
        Genre("1266", "Regional Indian", "1262", "Indian", art("g-regional")),
        Genre("punjabi", "Punjabi", "1266", "Regional Indian", art("g-punjabi")),
        Genre("1264", "Tamil", "1266", "Regional Indian", art("g-tamil")),
        Genre("1265", "Telugu", "1266", "Regional Indian", art("g-telugu")),
    )

    val explore = ExploreState(trending = Loadable.Loaded(trending), genres = Loadable.Loaded(genres))

    // Search for "nova".
    val results = SearchResults(
        query = "nova",
        songs = listOf(
            track("r1", "Nova", "Della Mars"),
            track("r2", "Glass Hours", "Nova Reyes"),
            track("r3", "Supernova Summer", "Theo Lane"),
            track("r4", "Novacane (Live at the Roundhouse)", "Heirloom Kids"),
            track("r5", "Bossa Nova Nights", "Luz Arena"),
        ),
        artists = listOf(
            Artist("ar1", "Nova Reyes", art("ar1")),
            Artist("ar2", "Nova9", art("ar2")),
            Artist("ar3", "Novalie", art("ar3")),
            Artist("ar4", "La Nova Orchestra", null),
        ),
        albums = listOf(
            AlbumResult("al1", "Glass Hours", "Nova Reyes", art("al1")),
            AlbumResult("al2", "Nova Tapes, Vol. 2", "Nova9", art("al2")),
            AlbumResult("al3", "Terra Nova", "Okomi", art("al3")),
        ),
    )

    val recents = listOf(
        RecentSearches.Item.Query("late night"),
        RecentSearches.Item.Artist(RecentSearches.Opened("ar1", "Nova Reyes", "Artist", art("ar1"))),
        RecentSearches.Item.Song(
            RecentSearches.Opened("r3", "Supernova Summer", "Song · Theo Lane", art("r3")),
            track("r3", "Supernova Summer", "Theo Lane"),
        ),
        RecentSearches.Item.Album(RecentSearches.Opened("al2", "Nova Tapes, Vol. 2", "Album · Nova9", art("al2"))),
        RecentSearches.Item.Query("okomi"),
    )

    private fun track(id: String, title: String, artist: String) = Track(id, title, artist, art(id), albumId = "album-$id")

    // A chart of [count] albums, with the handoff's long-title and long-artist cases near the top.
    fun chart(genre: String, count: Int = 50): List<TrendingAlbum> {
        val titles = listOf(
            "Glass Hours", "Songs for the Long Drive Home (Deluxe Edition)", "Mirrorball", "Saltwater Letters", "Forecast",
            "Big Weather", "The Last Car", "Paper Moons", "Static Bloom", "Low Signal", "Rooms", "Velvet Hours", "Undertow",
            "Halflight", "North of Here", "Late Ledger", "Cassette Summer", "Weekday Gods", "Corriente", "Patterns",
        )
        val artists = listOf(
            "Nova Reyes", "Okomi", "KAROL G, Judeline & rusowsky", "Della Mars", "Night Tram", "Heirloom Kids", "J. Mercer",
            "Luz Arena", "Sable", "ALIA", "Theo Lane", "Juno Vale",
        )
        return List(count) { i ->
            val title = if (genre == "Bollywood" && i == 0) "Kabhi Kabhi Lagta Hai Ki Hum Bhi Kuch Hain" else titles[i % titles.size]
            TrendingAlbum("$genre-$i", if (i < titles.size) title else "$title ${i / titles.size + 1}", artists[i % artists.size], art("$genre-$i"))
        }
    }
}

// A whole screen in Android Studio's preview: Rezo's theme on black, with made-up covers.
@Composable
internal fun ScreenPreview(content: @Composable () -> Unit) {
    RezoTheme {
        PreviewArtwork {
            Surface(color = MaterialTheme.colorScheme.background) { content() }
        }
    }
}
