package com.radioactive11.rezo.ui.player

import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.PlaybackStatus
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.QueueState

// Made-up songs and player states for previews and screenshot tests (the handoff prototypes'
// placeholder music). Covers are drawn as gradients there, so the links only need to differ.
internal object PlayerSamples {
    private fun track(id: String, title: String, artist: String, album: String?, seconds: Double) = Track(
        id = id,
        title = title,
        artist = artist,
        image = "https://example.com/cover/$id.jpg",
        artistId = "artist-$artist",
        albumId = album?.let { "album-$it" },
        album = album,
        durationSec = seconds,
    )

    val saltwater = track("t1", "Saltwater Letters", "Okomi", "Saltwater Letters", 208.0)
    val lowTide = track("t2", "Low Tide", "Okomi", "Saltwater Letters", 191.0)
    val glassHours = track("t3", "Glass Hours", "Nova Reyes", "Glass Hours", 224.0)
    val paperMoons = track("t4", "Paper Moons", "Harbour", "Paper Moons", 182.0)
    val ferryHorn = track("t5", "Ferry Horn", "Okomi", "Saltwater Letters", 236.0)
    val sundayPier = track("t6", "Sunday Pier", "Okomi", "Saltwater Letters", 201.0)
    val northernLine = track("t7", "Northern Line", "Mira Sol", "Commuter", 215.0)
    val neonRain = track("t8", "Neon Rain", "Kaito", "Night Bus", 199.0)
    val longTitle = track(
        "t9",
        "The Ocean Remembers Whatever We Drop (Extended Harbour Mix)",
        "Okomi, Nova Reyes and the Saltwater Choir",
        "Saltwater Letters (Deluxe Edition)",
        412.0,
    )

    val playing = PlayerState(track = saltwater, status = PlaybackStatus.PLAYING, durationSec = 208.0)
    val paused = playing.copy(status = PlaybackStatus.PAUSED)
    val loading = PlayerState(track = lowTide, status = PlaybackStatus.LOADING)
    val failed = PlayerState(
        track = glassHours,
        status = PlaybackStatus.FAILED,
        error = "We couldn’t play this song.",
        durationSec = 224.0,
    )
    val preview = PlayerState(track = paperMoons, status = PlaybackStatus.PLAYING, onPreview = true, durationSec = 30.0)
    val long = PlayerState(track = longTitle, status = PlaybackStatus.PLAYING, durationSec = 412.0)

    // A queue with all three sections: the user's own picks, the rest of the album, and autoplay's.
    val queue = QueueState(
        nowPlaying = QueueItem(saltwater, id = "q0"),
        upNext = listOf(QueueItem(glassHours, id = "q1"), QueueItem(paperMoons, id = "q2")),
        contextName = "Saltwater Letters",
        remaining = listOf(
            QueueItem(lowTide, id = "q3"),
            QueueItem(ferryHorn, id = "q4"),
            QueueItem(sundayPier, id = "q5"),
        ),
        suggested = listOf(
            QueueItem(northernLine, suggested = true, id = "q6"),
            QueueItem(neonRain, suggested = true, id = "q7"),
        ),
    )

    // The same queue a few songs into the session: "Played" sits above the song that's on.
    val queueWithPlayed = queue.copy(
        history = listOf(
            QueueItem(northernLine, id = "h1"),
            QueueItem(neonRain, id = "h2"),
            QueueItem(lowTide, id = "h3"),
        ),
    )

    // Now Playing's queue for a given song (it's the one playing).
    fun queueFor(state: PlayerState): QueueState {
        val track = state.track ?: return QueueState()
        return queue.copy(
            nowPlaying = QueueItem(track, id = "q0"),
            upNext = queue.upNext.filter { it.track.id != track.id },
        )
    }
}
