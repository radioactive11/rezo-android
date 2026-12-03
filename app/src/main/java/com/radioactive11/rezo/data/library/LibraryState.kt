package com.radioactive11.rezo.data.library

import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistMembers
import com.radioactive11.rezo.data.model.PlaylistPerson

enum class LibraryPhase { LOADING, LOADED, FAILED }

// Library's filter chips.
enum class LibraryFilter {
    PLAYLISTS,

    // Playlists with other people in them, or with the invite link on.
    SHARED,
    ARTISTS,
}

// Library's sort orders: Recents, Recently added, Alphabetical, Creator.
enum class LibrarySort { RECENTS, ADDED, ALPHABETICAL, CREATOR }

// Everything in your library at one moment: your playlists and the ones you joined (Liked songs
// among them), and the artists you follow.
data class LibraryState(
    val phase: LibraryPhase = LibraryPhase.LOADING,
    // In the server's order. Includes ones just deleted or left (see `hidden`).
    val playlists: List<Playlist> = emptyList(),
    // Newest follow first.
    val artists: List<Artist> = emptyList(),
    // Who's in each shared playlist, by playlist id.
    val members: Map<String, PlaylistMembers> = emptyMap(),
    // Pinned items' ids (LibraryItem.id).
    val pins: Set<String> = emptySet(),
    // Playlists deleted or left, hidden until their Undo notice closes.
    val hidden: Set<String> = emptySet(),
) {
    // Liked songs, once loaded.
    val liked: Playlist? get() = playlists.firstOrNull { it.isLiked }

    // Your own playlists and the ones you joined, for "Add to another playlist" (Liked songs isn't
    // one of them).
    val addablePlaylists: List<Playlist> get() = playlists.filter { !it.isLiked && it.id !in hidden }

    // The same, most recently changed first (the Add to playlist menu).
    val recentPlaylists: List<Playlist> get() = addablePlaylists.sortedByDescending { it.updated }

    fun playlist(id: String): Playlist? = playlists.firstOrNull { it.id == id }

    fun isFollowing(artistId: String): Boolean = artists.any { it.amId == artistId }

    fun isPinned(playlist: Playlist): Boolean = LibraryItem.id(playlist) in pins
}

// One tile (or row) in the library: Liked songs, a playlist or an artist.
data class LibraryItem(
    val id: String,
    val kind: Kind,
    // Ready to show: "Liked songs", the playlist's title or the artist's name.
    val name: String,
    // A playlist's first four covers; an artist's photo.
    val covers: List<String>,
    val playlist: Playlist?,
    val artist: Artist?,
    // A shared playlist's people, owner first, once they've loaded.
    val people: List<PlaylistPerson>,
    val pinned: Boolean,
    // Its place in the server's list.
    val order: Int,
    // Who made it, for the Creator sort: "You" for Liked songs, the owner's name, the artist.
    val creator: String,
) {
    enum class Kind { LIKED, PLAYLIST, ARTIST }

    // A collaborative playlist (not Liked songs).
    val isShared: Boolean get() = playlist?.isShared == true && kind == Kind.PLAYLIST

    companion object {
        fun id(playlist: Playlist): String = "playlist:${playlist.id}"
        fun id(artist: Artist): String = "artist:${artist.amId}"
    }
}
