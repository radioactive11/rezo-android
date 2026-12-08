package com.radioactive11.rezo.ui.menus

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.radioactive11.rezo.data.catalog.Catalog.SongSource
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.Track

/**
 * The long-press menus (handoff 11): any screen opens one with
 * `LocalItemMenus.current.open(MenuSubject.Song(track))`, and the app shell shows it
 * ([ItemMenuHost]), along with whatever the menu opens once it has closed: the playlist picker,
 * New playlist, Invite people, Sleep timer, or "Delete “Late nights”?".
 */
@Stable
class ItemMenus {
    // The menu that's open.
    var request by mutableStateOf<MenuRequest?>(null)
        private set

    // What a menu opened after it closed.
    internal var followUp by mutableStateOf<FollowUp?>(null)

    fun open(subject: MenuSubject, showsAlbum: Boolean = true, showsArtist: Boolean = true, opensArtist: Boolean = false) {
        request = MenuRequest(subject, showsAlbum, showsArtist, opensArtist)
    }

    internal fun close() {
        request = null
    }

    internal sealed interface FollowUp {
        // Every playlist you can add to, with New playlist… first.
        data class AddToPlaylist(val source: SongSource, val single: Track?) : FollowUp

        // New playlist, then the songs go in it.
        data class NewPlaylist(val source: SongSource) : FollowUp

        data class Invite(val playlistId: String) : FollowUp

        data object SleepTimer : FollowUp

        data class Delete(val playlist: Playlist) : FollowUp

        data class Leave(val playlist: Playlist) : FollowUp
    }
}

// The app's menus. The shell provides the one it shows; elsewhere (previews, tests) opening one
// does nothing.
val LocalItemMenus = staticCompositionLocalOf { ItemMenus() }
