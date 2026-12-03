package com.radioactive11.rezo.ui.artist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.player.PlayerState

// How releases are described on the artist, discography and album pages (the iPhone app's
// Release.details and kindAndYear), in the phone's language.

// "Album", "EP" or "Single".
@Composable
fun Release.Kind.label(): String = stringResource(
    when (this) {
        Release.Kind.ALBUM -> R.string.artist_kind_album
        Release.Kind.EP -> R.string.artist_kind_ep
        Release.Kind.SINGLE -> R.string.artist_kind_single
    },
)

// "Single · 2024", under a cover in a shelf or grid.
@Composable
fun Release.kindAndYear(): String = listOfNotNull(kind.label(), year?.toString()).joinToString(SEPARATOR)

// "Album · 12 songs", on the Latest release card.
@Composable
fun Release.details(): String = listOfNotNull(
    kind.label(),
    trackCount?.let { pluralStringResource(R.plurals.artist_song_count, it, it) },
).joinToString(SEPARATOR)

const val SEPARATOR = " · "

/**
 * What's on, as the artist and album pages need it: which song (to mark its row) and from which
 * album (to mark a release), and whether it's playing (moving bars, Pause on the buttons).
 */
@Immutable
data class PlayingNow(val trackId: String? = null, val albumId: String? = null, val isPlaying: Boolean = false) {
    constructor(state: PlayerState) : this(state.track?.id, state.track?.albumId, state.isPlaying)

    companion object {
        val Nothing = PlayingNow()
    }
}
