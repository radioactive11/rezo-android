package com.radioactive11.rezo.player

import androidx.annotation.StringRes
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Track

enum class PlaybackStatus {
    // Nothing loaded yet (or stopped on sign out).
    IDLE,

    // Getting the song's audio link, or waiting for the audio.
    LOADING,
    PLAYING,
    PAUSED,

    // The song can't play: `PlayerState.error` says so. Play tries again.
    FAILED,
}

// What the player shows: the song that's on and how it's going. The position moves too often to
// live here; see PlayerController.position.
data class PlayerState(
    val track: Track? = null,
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    // Shown instead of the artist when the song can't play ("We couldn't play this song.").
    val error: String? = null,
    // Playing Apple's 30-second preview because the full stream failed.
    val onPreview: Boolean = false,
    // The song's length in seconds; 0 until known.
    val durationSec: Double = 0.0,
    // Autoplay is asking for similar songs (Up next shows a spinner under its heading).
    val findingMore: Boolean = false,
    val sleepTimer: SleepTimer? = null,
) {
    val isPlaying: Boolean get() = status == PlaybackStatus.PLAYING
}

// When the music stops by itself: after a while, or at the end of the song that's on.
enum class SleepTimer(val seconds: Long?, @StringRes val label: Int) {
    MINUTES_15(15 * 60, R.string.engine_sleep_15),
    MINUTES_30(30 * 60, R.string.engine_sleep_30),
    HOUR(60 * 60, R.string.engine_sleep_60),
    END_OF_SONG(null, R.string.engine_sleep_song),
}
