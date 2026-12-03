package com.radioactive11.rezo.ui.artist

import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.ArtistAlbum
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.Loadable
import java.time.LocalDate

// Made-up artist pages for previews and screenshot tests (the handoff's placeholder artist). The
// image links are never loaded: previews draw a gradient for each.
object ArtistSamples {
    val artist = Artist(
        amId = "okomi",
        title = "Okomi",
        image = "https://example.com/artists/okomi.jpg",
        genreNames = listOf("Indie soul"),
        bio = "Okomi writes small songs about big water. Raised between Lagos and Lisbon, she recorded " +
            "Saltwater Letters on the ferry between two jobs: a phone, a borrowed nylon guitar and whatever " +
            "the harbour gave her. Her first EP, First Ferry, came out on a label run from a fishmonger's back room.",
        origin = "Lisbon, Portugal",
        bornOrFormed = "13 December 1994",
        isGroup = false,
    )

    val topSongs: List<Track> = listOf(
        "Saltwater Letters" to "Saltwater Letters",
        "Ferry Song" to "Saltwater Letters",
        "Paper Coast" to "Paper Coast",
        "Low Tide Radio" to "Saltwater Letters",
        "Harbour Lights" to "North of Here",
        "Gulls at Noon" to "Gulls at Noon",
        "North of Here" to "North of Here",
        "First Ferry" to "First Ferry",
    ).mapIndexed { i, (title, album) ->
        Track(
            id = "okomi-song-$i",
            title = title,
            artist = "Okomi",
            image = "https://example.com/covers/${album.lowercase().replace(' ', '-')}.jpg",
            artistId = "okomi",
            albumId = "album-${album.lowercase().replace(' ', '-')}",
            album = album,
            durationSec = 180.0 + i * 13,
        )
    }

    // The newest came out a few days ago, so its card says "Out now".
    private val newest = LocalDate.now().minusDays(6).toString()

    val releases: List<Release> = Release.newestFirst(
        listOf(
            ArtistAlbum("album-saltwater-letters", "Saltwater Letters", "https://example.com/covers/saltwater-letters.jpg", newest, 11),
            ArtistAlbum("album-paper-coast", "Paper Coast - EP", "https://example.com/covers/paper-coast.jpg", "2024-06-14", 5),
            ArtistAlbum("album-gulls-at-noon", "Gulls at Noon - Single", "https://example.com/covers/gulls-at-noon.jpg", "2024-02-02", 1),
            ArtistAlbum("album-north-of-here", "North of Here", "https://example.com/covers/north-of-here.jpg", "2022-09-30", 12),
            ArtistAlbum("album-first-ferry", "First Ferry - EP", "https://example.com/covers/first-ferry.jpg", "2021-04-09", 4),
            ArtistAlbum("album-blue-hour", "Blue Hour - Single", "https://example.com/covers/blue-hour.jpg", "2020-11-20", 2),
        ).map(::Release),
    )

    val similar: List<Artist> = listOf("Nova Reyes", "Lumen Fields", "Tide & Thread", "Marisol", "June Harbour", "Ostra")
        .mapIndexed { i, name ->
            Artist(amId = "similar-$i", title = name, image = if (i == 4) null else "https://example.com/artists/similar-$i.jpg")
        }

    // Everything there, as most artists have it.
    val loaded = ArtistState(
        id = artist.amId,
        routeName = artist.title,
        artist = Loadable.Loaded(artist),
        topSongs = Loadable.Loaded(topSongs),
        releases = Loadable.Loaded(releases),
        similar = Loadable.Loaded(similar),
        heroUrl = "https://example.com/artists/okomi-wide.jpg",
    )

    // Just opened from a link that knew the name.
    val loading = ArtistState(id = artist.amId, routeName = artist.title)

    // The artist couldn't be loaded.
    val failed = ArtistState(
        id = artist.amId,
        routeName = artist.title,
        artist = Loadable.Failed,
        topSongs = Loadable.Failed,
        releases = Loadable.Failed,
        similar = Loadable.Failed,
    )

    // A new artist with almost nothing yet: no photo, no top songs, one single, no bio, no
    // similar artists. A long name, so it has to shrink.
    val sparse = ArtistState(
        id = "new",
        artist = Loadable.Loaded(Artist(amId = "new", title = "The Midnight Harbour Collective", isGroup = true)),
        topSongs = Loadable.Loaded(emptyList()),
        releases = Loadable.Loaded(
            listOf(Release(ArtistAlbum("album-first-light", "First Light - Single", "https://example.com/covers/first-light.jpg", "2025-03-01", 1))),
        ),
        similar = Loadable.Loaded(emptyList()),
    )
}
