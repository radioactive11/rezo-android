package com.radioactive11.rezo.ui.album

import com.radioactive11.rezo.data.model.AlbumTrack
import com.radioactive11.rezo.data.model.AlbumWithTracks
import com.radioactive11.rezo.data.model.ArtistAlbum
import com.radioactive11.rezo.ui.artist.ArtistSamples
import com.radioactive11.rezo.ui.components.Loadable

// Made-up album pages for previews and screenshot tests (the handoff's placeholder album). The
// image links are never loaded: previews draw a gradient for each.
object AlbumSamples {
    private val okomi = ArtistSamples.artist

    private fun song(i: Int, name: String, seconds: Int, disc: Int? = null, artist: String? = null, number: Int = i + 1) = AlbumTrack(
        amId = "song-$disc-$i-${name.hashCode()}",
        name = name,
        artistName = artist ?: "Okomi",
        artistId = if (artist == null) okomi.amId else "guest-$i",
        durationMs = seconds * 1000,
        trackNumber = number,
        discNumber = disc,
    )

    private fun page(album: AlbumWithTracks, listed: ArtistAlbum? = null): AlbumState {
        val entries = albumEntries(album)
        return AlbumState(
            id = album.amId,
            routeTitle = album.title,
            album = Loadable.Loaded(album),
            entries = entries,
            artistId = mainArtist(entries),
            artist = okomi,
            releases = Loadable.Loaded(ArtistSamples.releases),
            listed = listed,
        )
    }

    // An album, with one song featuring a guest.
    val loaded: AlbumState = page(
        AlbumWithTracks(
            amId = "album-saltwater-letters",
            title = "Saltwater Letters",
            artistName = "Okomi",
            image = "https://example.com/covers/saltwater-letters.jpg",
            tracks = listOf(
                "Low Tide Radio" to 182, "Saltwater Letters" to 208, "Harbour Lights" to 251, "Undertow" to 174,
                "Gulls at Noon" to 217, "Ferry Song" to 241, "Paper Coast" to 192, "Cacilhas" to 108,
                "Blue Hour" to 260, "North of Here" to 235, "Wish You Were Here" to 306,
            ).mapIndexed { i, (name, seconds) -> song(i, name, seconds, artist = if (i == 3) "Okomi & Nova Reyes" else null) },
            releaseDate = "2025-11-07",
            recordLabel = "Harbour Records",
        ),
        listed = ArtistAlbum(
            amId = "album-saltwater-letters",
            title = "Saltwater Letters",
            image = "",
            releaseDate = "2025-11-07",
            genreNames = listOf("Indie soul", "Music"),
        ),
    )

    // A single: one song, "Single" in the line under the title.
    val single: AlbumState = page(
        AlbumWithTracks(
            amId = "album-gulls-at-noon",
            title = "Gulls at Noon - Single",
            artistName = "Okomi",
            image = "https://example.com/covers/gulls-at-noon.jpg",
            tracks = listOf(song(0, "Gulls at Noon", 217)),
            releaseDate = "2024-02-02",
            recordLabel = "Harbour Records",
            isSingle = true,
        ),
        listed = ArtistAlbum("album-gulls-at-noon", "Gulls at Noon - Single", "", "2024-02-02", 1, true, genreNames = listOf("Indie soul")),
    )

    // Two discs, each numbered from 1.
    val multiDisc: AlbumState = page(
        AlbumWithTracks(
            amId = "album-north-of-here-deluxe",
            title = "North of Here (Deluxe Edition)",
            artistName = "Okomi",
            image = "https://example.com/covers/north-of-here.jpg",
            tracks = listOf(
                song(0, "North of Here", 235, disc = 1),
                song(1, "Breakwater", 199, disc = 1),
                song(2, "Fog Signal", 221, disc = 1),
                song(3, "Ferry Song", 241, disc = 1),
                song(0, "North of Here (Demo)", 228, disc = 2, number = 1),
                song(1, "Breakwater (Live at Lux)", 266, disc = 2, number = 2),
                song(2, "Lighthouse Keeper", 3_912, disc = 2, number = 3),
            ),
            releaseDate = "2022-09-30",
            recordLabel = "Harbour Records",
        ),
    )

    // A title too long for two lines at full size, and a release with only a year.
    val longTitle: AlbumState = page(
        AlbumWithTracks(
            amId = "album-long",
            title = "The Long and Winding Ferry Ride Between Two Harbours at Dawn (Remastered Anniversary Edition) - EP",
            artistName = "Okomi",
            image = "https://example.com/covers/long-title.jpg",
            tracks = listOf(song(0, "The Long and Winding Ferry Ride Between Two Harbours at Dawn", 412), song(1, "Coda", 95)),
            releaseDate = "2019",
        ),
    )

    // Just opened from a link that knew the title.
    val loading = AlbumState(id = "album-saltwater-letters", routeTitle = "Saltwater Letters")

    val failed = AlbumState(id = "album-saltwater-letters", routeTitle = "Saltwater Letters", album = Loadable.Failed)
}
