package com.radioactive11.rezo.ui.menus

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.catalog.Catalog.SongSource
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.ShareLinks
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.SleepTimer

// What each long-press menu holds (handoff 11, 39b; the iPhone app's ItemMenu), worked out here
// only, so every screen's menu matches. The palette is the four icons at the top; the groups are
// the rows under it.
//
// Left out until rezo-srv has them, as on iPhone: saving albums, downloads, credits, unfollowing,
// release alerts, "Don't recommend", private playlists, reporting lyrics and lyric tees. There's
// no lyric card on Android yet, so a lyric's Share sends the line as text.

// One action. [short] is the palette's label when it's shorter ("Queue" for Add to queue). [on]
// (a liked song) draws it in the accent colour. [opensMore]: it opens another sheet (a chevron).
internal class MenuAction(
    val id: String,
    val label: String,
    @DrawableRes val icon: Int,
    val short: String? = null,
    val on: Boolean = false,
    val destructive: Boolean = false,
    val opensMore: Boolean = false,
    val run: () -> Unit,
)

internal class MenuContent(val palette: List<MenuAction>, val groups: List<List<MenuAction>>) {
    // Every action, in order (for tests).
    val all: List<MenuAction> get() = palette + groups.flatten()
}

// What the menu needs to know to show the right rows, read from the app's stores.
internal data class MenuFacts(
    // The subject's song is in Liked songs.
    val liked: Boolean = false,
    // You follow the artist.
    val following: Boolean = false,
    // The artist or playlist is pinned to the top of Library.
    val pinned: Boolean = false,
    val sleepTimer: SleepTimer? = null,
)

// What the rows do. The app's is AppMenuDoer; tests use one that does nothing.
internal interface MenuDoer {
    fun like(track: Track, liked: Boolean)
    fun likeAll(source: SongSource)
    fun play(source: SongSource, shuffled: Boolean, from: String)
    fun playNext(source: SongSource, from: String)
    fun addToQueue(source: SongSource, from: String)

    // [single]: the song, when it's one song (so the picker can tick where it already is).
    fun addToPlaylist(source: SongSource, single: Track?)
    fun share(url: String, title: String)
    fun shareSong(track: Track)
    fun shareLyric(line: LyricMenuLine)
    fun shareInvite(playlist: Playlist)
    fun songRadio(track: Track)
    fun artistRadio(artist: Artist)
    fun goToAlbum(id: String, title: String?)
    fun goToArtist(id: String, name: String?)
    fun goToAlbumArtist(album: MenuAlbum)
    fun follow(artist: Artist)
    fun togglePin(itemId: String)
    fun editPlaylist(playlist: Playlist)
    fun invite(playlist: Playlist)
    fun turnOffInvite(playlist: Playlist)
    fun makeCollaborative(playlist: Playlist)
    fun delete(playlist: Playlist)
    fun leave(playlist: Playlist)
    fun copy(text: String)
    fun playNow(item: QueueItem)
    fun moveToTop(item: QueueItem)
    fun removeFromQueue(item: QueueItem)
    fun openLyrics()
    fun sleepTimer()
    fun playOn()
}

internal fun menuContent(request: MenuRequest, facts: MenuFacts, res: Resources, doer: MenuDoer): MenuContent {
    val menu = MenuBuilder(request, facts, res, doer).build()
    return MenuContent(menu.palette, menu.groups.filter { it.isNotEmpty() })
}

private class MenuBuilder(
    private val request: MenuRequest,
    private val facts: MenuFacts,
    private val res: Resources,
    private val doer: MenuDoer,
) {
    fun build(): MenuContent = when (val subject = request.subject) {
        is MenuSubject.Song -> song(subject.track)
        is MenuSubject.Album -> album(subject.album)
        is MenuSubject.Artist -> artist(subject.artist)
        is MenuSubject.Playlist -> playlist(subject.playlist)
        is MenuSubject.Lyric -> lyric(subject.line)
        is MenuSubject.Queued -> queued(subject.item)
        is MenuSubject.NowPlaying -> nowPlaying(subject.track)
    }

    // Like · Play next · Queue · Share, then Add to playlist and Start song radio, then Go to album
    // and Go to artist.
    private fun song(track: Track): MenuContent {
        val source = SongSource.Tracks(listOf(track))
        return MenuContent(
            palette = listOf(
                like(track),
                action("next", R.string.menu_play_next, R.drawable.ic_playlist_play) { doer.playNext(source, "") },
                action("queue", R.string.menu_add_to_queue, R.drawable.ic_queue_music, short = R.string.menu_queue_short) {
                    doer.addToQueue(source, "")
                },
                shareSong(track),
            ),
            groups = listOf(
                listOf(addToPlaylist(source, track), songRadio(track)),
                listOfNotNull(goToAlbum(track), goToArtist(track)),
            ),
        )
    }

    // Shuffle · Play next · Queue · Share, then Add to playlist and Like all songs, then Go to
    // artist. (No Add to library: the server doesn't save albums.)
    private fun album(album: MenuAlbum): MenuContent {
        val source = SongSource.Album(album.id)
        val title = listOfNotNull(album.title, album.artist).joinToString(" · ")
        return MenuContent(
            palette = listOf(
                action("shuffle", R.string.menu_shuffle, R.drawable.ic_shuffle) { doer.play(source, shuffled = true, from = album.title) },
                action("next", R.string.menu_play_next, R.drawable.ic_playlist_play) { doer.playNext(source, album.title) },
                action("queue", R.string.menu_add_to_queue, R.drawable.ic_queue_music, short = R.string.menu_queue_short) {
                    doer.addToQueue(source, album.title)
                },
                action("share", R.string.menu_share, R.drawable.ic_share) { doer.share(album.shareUrl, title) },
            ),
            groups = listOf(
                listOf(
                    addToPlaylist(source, single = null),
                    action("likeall", R.string.menu_like_all, R.drawable.ic_favorite) { doer.likeAll(source) },
                ),
                if (request.showsArtist) {
                    listOf(action("artist", R.string.menu_go_to_artist, R.drawable.ic_artist) { doer.goToAlbumArtist(album) })
                } else {
                    emptyList()
                },
            ),
        )
    }

    // Follow · Play · Shuffle · Share, then Start artist radio. Once you follow them, Follow goes
    // (there's no unfollow yet), the radio takes its place, and Pin (to the top of Library) shows.
    private fun artist(artist: Artist): MenuContent {
        val source = SongSource.Artist(artist.amId)
        val name = res.getString(R.string.menu_top_songs_of, artist.title)
        val play = action("play", R.string.menu_play, R.drawable.ic_play_arrow_filled) { doer.play(source, shuffled = false, from = name) }
        val shuffle = action("shuffle", R.string.menu_shuffle, R.drawable.ic_shuffle) { doer.play(source, shuffled = true, from = name) }
        val share = action("share", R.string.menu_share, R.drawable.ic_share) { doer.share(ShareLinks.artist(artist.amId), artist.title) }
        val radio = action("radio", R.string.menu_artist_radio, R.drawable.ic_sensors, short = R.string.menu_radio_short) {
            doer.artistRadio(artist)
        }
        val open = if (request.opensArtist) {
            listOf(action("artist", R.string.menu_go_to_artist, R.drawable.ic_artist) { doer.goToArtist(artist.amId, artist.title) })
        } else {
            emptyList()
        }
        if (facts.following) {
            return MenuContent(palette = listOf(play, shuffle, radio, share), groups = listOf(open, listOf(pin(LibraryItem.id(artist)))))
        }
        val follow = action("follow", R.string.menu_follow, R.drawable.ic_person_add) { doer.follow(artist) }
        return MenuContent(palette = listOf(follow, play, shuffle, share), groups = listOf(open, listOf(radio)))
    }

    // Play · Shuffle · Play next · Share (the invite link, when it's on; else Add to queue), then
    // Edit playlist and Invite people (yours), then Pin and the invite link's switch, then Delete
    // playlist (yours) or Leave playlist (one you joined). Liked songs: the first four and Pin.
    private fun playlist(playlist: Playlist): MenuContent {
        val source = SongSource.Playlist(playlist.id)
        val name = if (playlist.isLiked) res.getString(R.string.engine_liked_songs) else playlist.title
        val mine = playlist.isMine && !playlist.isLiked

        val play = action("play", R.string.menu_play, R.drawable.ic_play_arrow_filled) { doer.play(source, shuffled = false, from = name) }
        val shuffle = action("shuffle", R.string.menu_shuffle, R.drawable.ic_shuffle) { doer.play(source, shuffled = true, from = name) }
        val next = action("next", R.string.menu_play_next, R.drawable.ic_playlist_play) { doer.playNext(source, name) }
        val queue = action("queue", R.string.menu_add_to_queue, R.drawable.ic_queue_music, short = R.string.menu_queue_short) {
            doer.addToQueue(source, name)
        }
        val share = playlist.inviteUrl?.let { action("share", R.string.menu_share, R.drawable.ic_share) { doer.shareInvite(playlist) } }

        val first = mutableListOf<MenuAction>()
        if (share != null) first += queue
        val second = mutableListOf(pin(LibraryItem.id(playlist)))
        val last = mutableListOf<MenuAction>()
        if (mine) {
            first += action("edit", R.string.menu_edit_playlist, R.drawable.ic_edit) { doer.editPlaylist(playlist) }
            first += action("invite", R.string.menu_invite, R.drawable.ic_person_add, opensMore = true) { doer.invite(playlist) }
            if (playlist.inviteCode != null) {
                second += action("link", R.string.menu_turn_off_link, R.drawable.ic_link_off) { doer.turnOffInvite(playlist) }
            } else if (playlist.memberCount == 0) {
                second += action("collab", R.string.menu_make_collaborative, R.drawable.ic_group) { doer.makeCollaborative(playlist) }
            }
            last += action("delete", R.string.menu_delete_playlist, R.drawable.ic_delete, destructive = true) { doer.delete(playlist) }
        } else if (!playlist.isLiked) {
            last += action("leave", R.string.menu_leave_playlist, R.drawable.ic_logout, destructive = true) { doer.leave(playlist) }
        }
        return MenuContent(palette = listOf(play, shuffle, next, share ?: queue), groups = listOf(first, second, last))
    }

    // Share (the line as text) · Copy · Play from here.
    private fun lyric(line: LyricMenuLine) = MenuContent(
        palette = listOf(
            action("share", R.string.menu_share, R.drawable.ic_share) { doer.shareLyric(line) },
            action("copy", R.string.menu_copy, R.drawable.ic_content_copy) { doer.copy(line.text) },
            action("here", R.string.menu_play_from_here, R.drawable.ic_play_circle, short = R.string.menu_play_here_short) {
                line.playFromHere()
            },
        ),
        groups = emptyList(),
    )

    // Play now · To top · Like · Share, then Add to playlist and the album and artist, then Remove
    // from queue (with Undo).
    private fun queued(item: QueueItem): MenuContent {
        val track = item.track
        return MenuContent(
            palette = listOf(
                action("now", R.string.menu_play_now, R.drawable.ic_play_arrow_filled) { doer.playNow(item) },
                action("top", R.string.menu_move_to_top, R.drawable.ic_vertical_align_top, short = R.string.menu_to_top_short) {
                    doer.moveToTop(item)
                },
                like(track),
                shareSong(track),
            ),
            groups = listOf(
                listOfNotNull(addToPlaylist(SongSource.Tracks(listOf(track)), track), goToAlbum(track), goToArtist(track)),
                listOf(
                    action("remove", R.string.menu_remove_from_queue, R.drawable.ic_do_not_disturb_on, destructive = true) {
                        doer.removeFromQueue(item)
                    },
                ),
            ),
        )
    }

    // Like · Playlist · Lyrics · Share, then the album, the artist and song radio, then Sleep timer
    // and Play on… (where the music plays).
    private fun nowPlaying(track: Track): MenuContent {
        val sleep = facts.sleepTimer?.let { res.getString(R.string.menu_sleep_timer_set, res.getString(it.label)) }
            ?: res.getString(R.string.menu_sleep_timer)
        return MenuContent(
            palette = listOf(
                like(track),
                addToPlaylist(SongSource.Tracks(listOf(track)), track, short = R.string.menu_playlist_short),
                action("lyrics", R.string.menu_lyrics, R.drawable.ic_lyrics) { doer.openLyrics() },
                shareSong(track),
            ),
            groups = listOf(
                listOfNotNull(goToAlbum(track), goToArtist(track), songRadio(track)),
                listOf(
                    MenuAction("sleep", sleep, R.drawable.ic_bedtime, on = facts.sleepTimer != null, opensMore = true, run = doer::sleepTimer),
                    action("output", R.string.menu_play_on, R.drawable.ic_speaker_group) { doer.playOn() },
                ),
            ),
        )
    }

    // MARK: Shared rows

    private fun like(track: Track): MenuAction {
        val liked = facts.liked
        return MenuAction(
            id = "like",
            label = res.getString(if (liked) R.string.menu_unlike else R.string.menu_like),
            short = res.getString(if (liked) R.string.menu_liked_short else R.string.menu_like),
            icon = if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite,
            on = liked,
            run = { doer.like(track, !liked) },
        )
    }

    private fun shareSong(track: Track) = action("share", R.string.menu_share, R.drawable.ic_share) { doer.shareSong(track) }

    private fun addToPlaylist(source: SongSource, single: Track?, @StringRes short: Int? = null) =
        action("addpl", R.string.menu_add_to_playlist, R.drawable.ic_playlist_add, short = short, opensMore = true) {
            doer.addToPlaylist(source, single)
        }

    private fun songRadio(track: Track) = action("radio", R.string.menu_song_radio, R.drawable.ic_sensors) { doer.songRadio(track) }

    private fun goToAlbum(track: Track): MenuAction? {
        val id = track.albumId?.takeIf { request.showsAlbum } ?: return null
        return action("album", R.string.menu_go_to_album, R.drawable.ic_album) { doer.goToAlbum(id, track.album) }
    }

    private fun goToArtist(track: Track): MenuAction? {
        val id = track.artistId?.takeIf { request.showsArtist } ?: return null
        return action("artist", R.string.menu_go_to_artist, R.drawable.ic_artist) { doer.goToArtist(id, track.artist) }
    }

    private fun pin(itemId: String): MenuAction {
        val pinned = facts.pinned
        return action(
            "pin",
            if (pinned) R.string.menu_unpin else R.string.menu_pin,
            if (pinned) R.drawable.ic_push_pin_filled else R.drawable.ic_push_pin,
        ) { doer.togglePin(itemId) }
    }

    private fun action(
        id: String,
        @StringRes label: Int,
        @DrawableRes icon: Int,
        @StringRes short: Int? = null,
        destructive: Boolean = false,
        opensMore: Boolean = false,
        run: () -> Unit,
    ) = MenuAction(
        id = id,
        label = res.getString(label),
        icon = icon,
        short = short?.let(res::getString),
        destructive = destructive,
        opensMore = opensMore,
        run = run,
    )
}
