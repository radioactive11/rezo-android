package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.SleepTimer
import com.radioactive11.rezo.ui.library.LibrarySamples
import com.radioactive11.rezo.ui.menus.ItemMenuSheet
import com.radioactive11.rezo.ui.menus.LyricMenuLine
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuDoer
import com.radioactive11.rezo.ui.menus.MenuFacts
import com.radioactive11.rezo.ui.menus.MenuRequest
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.menus.menuContent
import java.lang.reflect.Proxy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The long-press menus (handoff 11), one picture per kind of thing, as the sheet opens over a page.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MenuScreenshots {
    @get:Rule val screenshots = ScreenshotRule()

    private val track = Track(
        id = "t1",
        title = "Cruel Summer",
        artist = "Taylor Swift",
        image = "https://example.com/lover.jpg",
        artistId = "a1",
        albumId = "al1",
        album = "Lover",
    )

    @Test
    fun likedSong() = menu("menu_song", MenuSubject.Song(track), MenuFacts(liked = true))

    @Test
    fun album() = menu(
        "menu_album",
        MenuSubject.Album(MenuAlbum(id = "al1", title = "Lover", artist = "Taylor Swift", image = "https://example.com/lover.jpg")),
    )

    @Test
    fun artist() = menu("menu_artist", MenuSubject.Artist(LibrarySamples.okomi))

    @Test
    fun followedArtist() = menu("menu_artist_followed", MenuSubject.Artist(LibrarySamples.okomi), MenuFacts(following = true, pinned = true))

    // Yours, with its invite link on: the longest menu.
    @Test
    fun yourPlaylist() = menu("menu_playlist", MenuSubject.Playlist(LibrarySamples.roadTrip))

    @Test
    fun likedSongs() = menu("menu_playlist_liked", MenuSubject.Playlist(LibrarySamples.liked))

    @Test
    fun lyricLine() = menu("menu_lyric", MenuSubject.Lyric(LyricMenuLine("I'm drunk in the back of the car", track) {}))

    @Test
    fun queued() = menu("menu_queued", MenuSubject.Queued(QueueItem(track)))

    @Test
    fun miniPlayerWithSleepTimer() =
        menu("menu_now_playing", MenuSubject.NowPlaying(track), MenuFacts(liked = true, sleepTimer = SleepTimer.MINUTES_30))

    private fun menu(name: String, subject: MenuSubject, facts: MenuFacts = MenuFacts()) =
        screenshots.captureWithSheets(name) { Menu(subject, facts) }
}

@Composable
private fun Menu(subject: MenuSubject, facts: MenuFacts) {
    val content = menuContent(MenuRequest(subject), facts, LocalContext.current.resources, NothingDoer)
    ItemMenuSheet(subject, content, onDismiss = {})
}

// Rows that do nothing: the pictures only need to see them.
private val NothingDoer = Proxy.newProxyInstance(MenuDoer::class.java.classLoader, arrayOf(MenuDoer::class.java)) { _, _, _ -> null } as MenuDoer
