package com.radioactive11.rezo.ui.menus

import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.ShareLinks
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.data.model.Artist as ArtistModel
import com.radioactive11.rezo.data.model.Playlist as PlaylistModel

/**
 * What a long-press menu is about (handoff 11, 39b "Palette"; the iPhone app's MenuSubject). One
 * menu per kind of thing, the same on every screen it shows on.
 */
sealed interface MenuSubject {
    data class Song(val track: Track) : MenuSubject

    data class Album(val album: MenuAlbum) : MenuSubject

    data class Artist(val artist: ArtistModel) : MenuSubject

    // Yours, one you joined, or Liked songs.
    data class Playlist(val playlist: PlaylistModel) : MenuSubject

    // A line in the lyrics.
    data class Lyric(val line: LyricMenuLine) : MenuSubject

    // A song in the queue.
    data class Queued(val item: QueueItem) : MenuSubject

    // The mini player: the song that's on.
    data class NowPlaying(val track: Track) : MenuSubject

    // The song whose heart the menu shows, if it has one.
    val likeableTrack: Track?
        get() = when (this) {
            is Song -> track
            is NowPlaying -> track
            is Queued -> item.track
            else -> null
        }
}

/**
 * An album, from whichever list it showed in. [artistId] when that list knew it; otherwise Go to
 * artist finds it from the album's songs.
 */
data class MenuAlbum(
    val id: String,
    val title: String,
    val artist: String?,
    val artistId: String? = null,
    val image: String,
) {
    val shareUrl: String get() = ShareLinks.album(id)

    companion object {
        fun of(album: TrendingAlbum) =
            MenuAlbum(album.amId, Release.plainTitle(album.name), album.artistName, image = album.image)

        fun of(album: AlbumResult) =
            MenuAlbum(album.amId, Release.plainTitle(album.title), album.artistName, image = album.image)

        // One of an artist's releases, on their page (or an album's "More by").
        fun of(release: Release, artist: String?, artistId: String?) =
            MenuAlbum(release.id, release.title, artist, artistId, release.image)
    }
}

/**
 * A line of the lyrics, the song it's from, and the lyrics' own jump to it (which scrolls them
 * there too). Not a data class: two menus for the same line are still two menus.
 */
class LyricMenuLine(val text: String, val track: Track, val playFromHere: () -> Unit)

/**
 * A menu as a screen asks for it. [showsAlbum] / [showsArtist]: false on that album's or artist's
 * own page, where going there would go nowhere. [opensArtist]: an artist whose tap doesn't open
 * their page (Home's artist bubbles filter the songs instead) gets Go to artist.
 */
data class MenuRequest(
    val subject: MenuSubject,
    val showsAlbum: Boolean = true,
    val showsArtist: Boolean = true,
    val opensArtist: Boolean = false,
)
