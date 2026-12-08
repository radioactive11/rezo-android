package com.radioactive11.rezo.ui.menus

import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.SleepTimer
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// Which rows each long-press menu shows (handoff 11, as the iPhone app's ItemMenu has them), and
// that a row does what it says.
@RunWith(RobolectricTestRunner::class)
class MenuContentTest {
    private val res = RuntimeEnvironment.getApplication().resources

    // Records what the rows asked for, by name.
    private val calls = mutableListOf<String>()
    private val doer = Proxy.newProxyInstance(MenuDoer::class.java.classLoader, arrayOf(MenuDoer::class.java)) { _, method, _ ->
        calls += method.name
        null
    } as MenuDoer

    private val track = Track(id = "t1", title = "Cruel Summer", artist = "Taylor Swift", image = "", artistId = "a1", albumId = "al1")
    private val artist = Artist(amId = "a1", title = "Taylor Swift")
    private val owner = PlaylistPerson(id = "u1", isYou = true)

    private fun playlist(kind: String = "user", role: String = "owner", members: Int = 0, invite: String? = null) = Playlist(
        id = "p1",
        kind = kind,
        title = "Late nights",
        role = role,
        owner = owner,
        memberCount = members,
        inviteCode = invite,
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z",
    )

    private fun menu(subject: MenuSubject, facts: MenuFacts = MenuFacts(), showsAlbum: Boolean = true, showsArtist: Boolean = true, opensArtist: Boolean = false) =
        menuContent(MenuRequest(subject, showsAlbum, showsArtist, opensArtist), facts, res, doer)

    private fun MenuContent.paletteIds() = palette.map { it.id }

    private fun MenuContent.groupIds() = groups.map { group -> group.map { it.id } }

    private fun MenuContent.action(id: String) = all.single { it.id == id }

    @Test
    fun song() {
        val menu = menu(MenuSubject.Song(track))
        assertEquals(listOf("like", "next", "queue", "share"), menu.paletteIds())
        assertEquals(listOf(listOf("addpl", "radio"), listOf("album", "artist")), menu.groupIds())
        assertEquals("Queue", menu.action("queue").short)
        assertEquals("Like", menu.action("like").label)
        assertFalse(menu.action("like").on)
    }

    @Test
    fun likedSongShowsUnlikeInOrange() {
        val like = menu(MenuSubject.Song(track), MenuFacts(liked = true)).action("like")
        assertEquals("Unlike", like.label)
        assertEquals("Liked", like.short)
        assertTrue(like.on)
        like.run()
        assertEquals(listOf("like"), calls)
    }

    @Test
    fun songOnItsOwnAlbumOrArtistPageLeavesThatOut() {
        assertEquals(listOf(listOf("addpl", "radio"), listOf("artist")), menu(MenuSubject.Song(track), showsAlbum = false).groupIds())
        assertEquals(listOf(listOf("addpl", "radio"), listOf("album")), menu(MenuSubject.Song(track), showsArtist = false).groupIds())
        // A song that doesn't know its album or artist has neither row (and no empty group).
        val bare = track.copy(albumId = null, artistId = null)
        assertEquals(listOf(listOf("addpl", "radio")), menu(MenuSubject.Song(bare)).groupIds())
    }

    @Test
    fun album() {
        val album = MenuAlbum(id = "al1", title = "Lover", artist = "Taylor Swift", image = "")
        assertEquals(listOf("shuffle", "next", "queue", "share"), menu(MenuSubject.Album(album)).paletteIds())
        assertEquals(listOf(listOf("addpl", "likeall"), listOf("artist")), menu(MenuSubject.Album(album)).groupIds())
        assertEquals(listOf(listOf("addpl", "likeall")), menu(MenuSubject.Album(album), showsArtist = false).groupIds())
    }

    @Test
    fun artistYouDontFollow() {
        val menu = menu(MenuSubject.Artist(artist))
        assertEquals(listOf("follow", "play", "shuffle", "share"), menu.paletteIds())
        assertEquals(listOf(listOf("radio")), menu.groupIds())
        // Home's bubbles filter the songs, so their menu can open the page.
        assertEquals(listOf(listOf("artist"), listOf("radio")), menu(MenuSubject.Artist(artist), opensArtist = true).groupIds())
    }

    @Test
    fun artistYouFollowSwapsFollowForRadioAndCanBePinned() {
        val menu = menu(MenuSubject.Artist(artist), MenuFacts(following = true))
        assertEquals(listOf("play", "shuffle", "radio", "share"), menu.paletteIds())
        assertEquals(listOf(listOf("pin")), menu.groupIds())
        assertEquals("Radio", menu.action("radio").short)
        assertEquals("Pin", menu.action("pin").label)
        assertEquals("Unpin", menu(MenuSubject.Artist(artist), MenuFacts(following = true, pinned = true)).action("pin").label)
    }

    @Test
    fun yourPlaylist() {
        val menu = menu(MenuSubject.Playlist(playlist()))
        // No invite link: nothing to share, so Add to queue takes its place.
        assertEquals(listOf("play", "shuffle", "next", "queue"), menu.paletteIds())
        assertEquals(listOf(listOf("edit", "invite"), listOf("pin", "collab"), listOf("delete")), menu.groupIds())
        assertTrue(menu.action("delete").destructive)
        menu.action("delete").run()
        assertEquals(listOf("delete"), calls)
    }

    @Test
    fun yourPlaylistWithItsInviteLinkOn() {
        val menu = menu(MenuSubject.Playlist(playlist(members = 2, invite = "abc")))
        assertEquals(listOf("play", "shuffle", "next", "share"), menu.paletteIds())
        assertEquals(listOf(listOf("queue", "edit", "invite"), listOf("pin", "link"), listOf("delete")), menu.groupIds())
    }

    @Test
    fun aPlaylistYouJoinedCanBeLeftNotDeleted() {
        val menu = menu(MenuSubject.Playlist(playlist(role = "member", members = 3)))
        assertEquals(listOf("play", "shuffle", "next", "queue"), menu.paletteIds())
        assertEquals(listOf(listOf("pin"), listOf("leave")), menu.groupIds())
    }

    @Test
    fun likedSongsHasTheFourAndPin() {
        val menu = menu(MenuSubject.Playlist(playlist(kind = "liked")))
        assertEquals(listOf("play", "shuffle", "next", "queue"), menu.paletteIds())
        assertEquals(listOf(listOf("pin")), menu.groupIds())
    }

    @Test
    fun lyricLine() {
        var playedFromHere = false
        val menu = menu(MenuSubject.Lyric(LyricMenuLine("I'm drunk in the back of the car", track) { playedFromHere = true }))
        assertEquals(listOf("share", "copy", "here"), menu.paletteIds())
        assertTrue(menu.groups.isEmpty())
        assertEquals("Play here", menu.action("here").short)
        menu.action("here").run()
        assertTrue(playedFromHere)
    }

    @Test
    fun songInTheQueue() {
        val menu = menu(MenuSubject.Queued(QueueItem(track)))
        assertEquals(listOf("now", "top", "like", "share"), menu.paletteIds())
        assertEquals(listOf(listOf("addpl", "album", "artist"), listOf("remove")), menu.groupIds())
        assertTrue(menu.action("remove").destructive)
        menu.action("remove").run()
        assertEquals(listOf("removeFromQueue"), calls)
    }

    @Test
    fun miniPlayer() {
        val menu = menu(MenuSubject.NowPlaying(track))
        assertEquals(listOf("like", "addpl", "lyrics", "share"), menu.paletteIds())
        assertEquals("Playlist", menu.action("addpl").short)
        assertEquals(listOf(listOf("album", "artist", "radio"), listOf("sleep", "output")), menu.groupIds())
        assertEquals("Sleep timer", menu.action("sleep").label)
        val timed = menu(MenuSubject.NowPlaying(track), MenuFacts(sleepTimer = SleepTimer.MINUTES_30)).action("sleep")
        assertEquals("Sleep timer · 30 minutes", timed.label)
        assertTrue(timed.on)
    }
}
