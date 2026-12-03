package com.radioactive11.rezo.ui.home

import com.radioactive11.rezo.data.auth.AppUser
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.RankedSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.Loadable

// Made-up Home data for previews and screenshot tests (names from the handoff's prototype). The
// image links aren't real: previews draw a gradient for each one.
object HomeSamples {
    val user = AppUser(
        id = "user_sample",
        name = "Maya Chen",
        email = "maya@example.com",
        imageUrl = null,
        hasPhoto = false,
        initial = "M",
    )

    val artists: List<Artist> = listOf("Okomi", "Nova Reyes", "J. Mercer", "ALIA", "Luz Arena", "Night Tram", "Della Mars")
        .mapIndexed { i, name -> Artist(amId = "artist$i", title = name, image = "https://example.com/artist/$i.jpg") }

    val chart: List<RankedSong> = listOf(
        "Glass Hours" to "Nova Reyes",
        "Saltwater Letters" to "Okomi",
        "Forecast" to "Neon Weather",
        "NO TE OLVIDO" to "Luz Arena",
        "Dollar Signs, Dimmed" to "J. Mercer",
        "Big Weather" to "Della Mars",
        "The Last Car" to "Night Tram",
        "Mirrorball" to "Heirloom Kids",
        "Ferry Song" to "Okomi",
        "Low Tide" to "Juno Vale",
    ).ranked("chart")

    val okomiTopSongs: List<RankedSong> = listOf(
        "Saltwater Letters" to "Okomi",
        "Ferry Song" to "Okomi",
        "Paper Coast" to "Okomi",
        "Static Bloom" to "Okomi",
        "Undertow" to "Okomi",
        "Blue Hour" to "Okomi",
    ).ranked("okomi")

    val genres: List<Genre> = listOf(
        Genre("14", "Pop", image = "https://example.com/genre/pop.jpg"),
        Genre("18", "Hip-Hop/Rap", image = "https://example.com/genre/hiphop.jpg"),
        Genre("punjabi", "Punjabi", image = "https://example.com/genre/punjabi.jpg"),
        Genre("15", "R&B/Soul", image = "https://example.com/genre/rnb.jpg"),
        Genre("20", "Alternative", image = "https://example.com/genre/alt.jpg"),
        // No chart, so no tile.
        Genre("34", "Music"),
    )

    val loaded = HomeState(
        phase = HomePhase.LOADED,
        artists = artists,
        chart = chart,
        chartName = "Top 100: Global",
        genres = genres,
    )

    // Okomi tapped: their top songs in place of Trending.
    val artistPicked = loaded.copy(
        selectedArtist = artists[0],
        topSongs = mapOf(artists[0].id to Loadable.Loaded(okomiTopSongs)),
    )

    // Someone who follows no one yet.
    val newUser = loaded.copy(artists = emptyList())

    val loading = HomeState()

    val failed = HomeState(phase = HomePhase.FAILED)

    // Names too long for their space, to check they end in "…" rather than pushing things around.
    private val longArtists: List<Artist> = listOf(
        "The Extraordinarily Long-Named Orchestra of Somewhere",
        "Okomi",
        "Mother Tongue & The Midnight Choir",
        "Valentina Sur y Los Hermanos",
        "QUIETHOUSE",
    ).mapIndexed { i, name -> Artist(amId = "long$i", title = name, image = if (i == 3) "" else "https://example.com/long/$i.jpg") }

    val longNames = loaded.copy(
        artists = longArtists,
        selectedArtist = longArtists[0],
        topSongs = mapOf(
            longArtists[0].id to Loadable.Loaded(
                listOf(
                    "A Song Whose Title Goes On and On Past the Edge of the Card" to longArtists[0].title,
                    "Concerto for Strings, Brass, Rain and a Broken Radio (Live at the Hall)" to longArtists[0].title,
                    "Short" to longArtists[0].title,
                    "Spring in Tucson (with Ray Cole, Adèle Voss and Marcus Lyle) [Extended Mix]" to "${longArtists[0].title}, Ray Cole, Adèle Voss",
                    "Overture" to longArtists[0].title,
                ).ranked("long"),
            ),
        ),
    )

    private fun List<Pair<String, String>>.ranked(prefix: String): List<RankedSong> =
        mapIndexed { i, (title, artist) ->
            RankedSong(
                Track(id = "$prefix$i", title = title, artist = artist, image = "https://example.com/$prefix/$i.jpg"),
                rank = i + 1,
            )
        }
}
