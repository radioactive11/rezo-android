package com.radioactive11.rezo.ui.shell

import android.content.res.Resources
import androidx.annotation.StringRes
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.Notices
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.library.LibraryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A link into the app (the iPhone app's AppLink), on the same paths as the web player's pages:
 * listen.rezonance.in/album/{id} is rezo://album/{id}. The web player's "Open in the Rezo app"
 * banner sends these; on Android it hands Chrome an intent:// link, which Chrome turns into the
 * rezo:// one before it reaches MainActivity.
 * - rezo://album/{id}     the album
 * - rezo://artist/{id}    the artist
 * - rezo://playlist/{id}  the playlist
 * - rezo://track/{id}     the song's album, as the web's /track/{id} does
 * - rezo://join/{code}    joins a shared playlist, then opens it
 *
 * Anything else (rezo:// on its own, a page the app doesn't have) just opens the app. Sign-in's
 * return address, clerk://com.radioactive11.rezo.callback, never gets here: Clerk's own screen
 * takes it.
 */
sealed interface AppLink {
    data class Album(val id: String) : AppLink

    data class Artist(val id: String) : AppLink

    data class Playlist(val id: String) : AppLink

    data class Track(val id: String) : AppLink

    data class Join(val code: String) : AppLink

    companion object {
        const val SCHEME = "rezo"

        // The link in `url` (an intent's data, as text), or null when there's no page for it.
        fun parse(url: String?): AppLink? {
            if (url == null) return null
            val scheme = url.substringBefore(':', missingDelimiterValue = "")
            if (!scheme.equals(SCHEME, ignoreCase = true)) return null
            // In rezo://album/123, "album" is the page and "123" its id. Anything after ? (or #)
            // is ignored, and so is anything after the id.
            val parts = url.substringAfter(':')
                .substringBefore('?')
                .substringBefore('#')
                .split('/')
                .filter { it.isNotEmpty() }
            if (parts.size < 2) return null
            val id = parts[1]
            if (!isPlainId(id)) return null
            return when (parts[0].lowercase()) {
                "album" -> Album(id)
                "artist" -> Artist(id)
                "playlist" -> Playlist(id)
                "track" -> Track(id)
                "join" -> Join(id)
                else -> null
            }
        }

        // Ids keep to the characters the web player puts in these links (letters, digits, . _ -),
        // so an id like "..%2Flikes" can't point the app's server calls at another address.
        private val plainId = Regex("[A-Za-z0-9._-]{1,128}")

        private fun isPlainId(id: String): Boolean = plainId.matches(id) && id != "." && id != ".."
    }
}

// Why joining a shared playlist didn't work, from the server's answer (as the web's JoinScreen and
// the iPhone app say it), and how long the message stays up.
enum class JoinFailure(@StringRes val message: Int, val seconds: Double) {
    // 404 or 400: no playlist has that code (any more: the owner turned the link off or made a new one).
    DeadLink(R.string.link_join_dead, 4.0),

    // 409: the playlist has as many people as it can.
    Full(R.string.link_join_full, 3.0),

    // No connection, or the server had a problem.
    Other(R.string.link_join_failed, 2.2),
    ;

    companion object {
        fun of(status: Int): JoinFailure = when (status) {
            404, 400 -> DeadLink
            409 -> Full
            else -> Other
        }
    }
}

/**
 * The last link that arrived, kept until the signed-in app opens it: one that comes in on the login
 * screen opens once you've signed in. MainActivity puts links in; the signed-in app (RezoApp) opens
 * them. It's AppGraph.links, so it outlives the screen (turning the phone, signing in).
 */
class LinkInbox {
    private val _pending = MutableStateFlow<AppLink?>(null)
    val pending: StateFlow<AppLink?> = _pending.asStateFlow()

    // A newer link replaces one that hasn't opened yet.
    fun receive(link: AppLink) {
        _pending.value = link
    }

    // `link` has opened: forgets it, unless a newer one has come in since.
    fun opened(link: AppLink) {
        _pending.compareAndSet(link, null)
    }
}

/**
 * Opens the page the link is for, in the tab you're on (the iPhone app's AppLink.open). A song
 * opens its album; an invite joins the playlist (safe if you're already in it), then opens it.
 * When that can't be done, a short message says why.
 */
suspend fun AppLink.open(
    navigator: Navigator,
    api: RezoApi,
    library: LibraryStore,
    notices: Notices,
    resources: Resources,
) {
    when (this) {
        is AppLink.Album -> navigator.open(Route.Album(id))
        is AppLink.Artist -> navigator.open(Route.Artist(id))
        is AppLink.Playlist -> navigator.open(Route.Playlist(id))
        is AppLink.Track -> {
            val album = try {
                api.trackAlbumId(id)
            } catch (e: ApiError) {
                null
            }
            if (album.isNullOrEmpty()) {
                notices.show(resources.getString(R.string.link_song_failed))
            } else {
                navigator.open(Route.Album(album))
            }
        }
        is AppLink.Join -> {
            val joined = try {
                api.joinPlaylist(code)
            } catch (e: ApiError) {
                val failure = JoinFailure.of(e.status)
                notices.show(resources.getString(failure.message), failure.seconds)
                return
            }
            library.reload()
            navigator.open(Route.Playlist(joined.id, joined.title))
        }
    }
}
