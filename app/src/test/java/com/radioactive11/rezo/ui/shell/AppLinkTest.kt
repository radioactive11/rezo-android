package com.radioactive11.rezo.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Reading rezo:// links (AppLink.parse), what a failed join says, and the inbox that keeps a link
// until the signed-in app opens it.
class AppLinkTest {
    @Test
    fun readsEachPage() {
        assertEquals(AppLink.Album("1445726870"), AppLink.parse("rezo://album/1445726870"))
        assertEquals(AppLink.Artist("909253"), AppLink.parse("rezo://artist/909253"))
        assertEquals(
            AppLink.Playlist("0b6a3f0e-5d1c-4a43-9d7e-2f1f0c3b8a11"),
            AppLink.parse("rezo://playlist/0b6a3f0e-5d1c-4a43-9d7e-2f1f0c3b8a11"),
        )
        assertEquals(AppLink.Track("1445726993"), AppLink.parse("rezo://track/1445726993"))
        assertEquals(AppLink.Join("Xy_9-aBc"), AppLink.parse("rezo://join/Xy_9-aBc"))
    }

    @Test
    fun ignoresWhatComesAfterTheId() {
        assertEquals(AppLink.Album("123"), AppLink.parse("rezo://album/123?track=456"))
        assertEquals(AppLink.Album("123"), AppLink.parse("rezo://album/123#top"))
        assertEquals(AppLink.Album("123"), AppLink.parse("rezo://album/123/"))
        assertEquals(AppLink.Album("123"), AppLink.parse("rezo://album/123/more"))
    }

    @Test
    fun schemeAndPageCanBeInAnyCase() {
        assertEquals(AppLink.Album("123"), AppLink.parse("REZO://Album/123"))
    }

    @Test
    fun idsCanHaveDots() {
        assertEquals(AppLink.Playlist("pl.u-abc123"), AppLink.parse("rezo://playlist/pl.u-abc123"))
    }

    @Test
    fun linksWithNoPageOnlyOpenTheApp() {
        assertNull(AppLink.parse(null))
        assertNull(AppLink.parse(""))
        assertNull(AppLink.parse("rezo://"))
        assertNull(AppLink.parse("rezo:"))
        assertNull(AppLink.parse("rezo://album"))
        assertNull(AppLink.parse("rezo://album/"))
        assertNull(AppLink.parse("rezo://album?id=123"))
        assertNull(AppLink.parse("rezo://genre/20"))
        assertNull(AppLink.parse("rezo://callback"))
    }

    @Test
    fun otherAddressesAreNotLinks() {
        assertNull(AppLink.parse("https://listen.rezonance.in/album/123"))
        assertNull(AppLink.parse("clerk://com.radioactive11.rezo.callback"))
        assertNull(AppLink.parse("rezonance://album/123"))
        assertNull(AppLink.parse("album/123"))
    }

    @Test
    fun turnsAwayIdsThatArentPlain() {
        assertNull(AppLink.parse("rezo://playlist/.."))
        assertNull(AppLink.parse("rezo://playlist/."))
        assertNull(AppLink.parse("rezo://playlist/..%2Flikes"))
        assertNull(AppLink.parse("rezo://join/abc def"))
        assertNull(AppLink.parse("rezo://album/12%203"))
        assertNull(AppLink.parse("rezo://album/" + "1".repeat(129)))
        assertEquals(AppLink.Album("1".repeat(128)), AppLink.parse("rezo://album/" + "1".repeat(128)))
    }

    @Test
    fun aFailedJoinSaysWhy() {
        assertEquals(JoinFailure.DeadLink, JoinFailure.of(404))
        assertEquals(JoinFailure.DeadLink, JoinFailure.of(400))
        assertEquals(JoinFailure.Full, JoinFailure.of(409))
        assertEquals(JoinFailure.Other, JoinFailure.of(500))
        assertEquals(JoinFailure.Other, JoinFailure.of(401))
        // No connection.
        assertEquals(JoinFailure.Other, JoinFailure.of(0))
    }

    @Test
    fun theInboxKeepsALinkUntilItHasOpened() {
        val inbox = LinkInbox()
        val album = AppLink.Album("1")
        inbox.receive(album)
        assertEquals(album, inbox.pending.value)

        inbox.opened(album)
        assertNull(inbox.pending.value)
    }

    @Test
    fun aNewerLinkIsntForgottenWhenAnOlderOneOpens() {
        val inbox = LinkInbox()
        val album = AppLink.Album("1")
        val artist = AppLink.Artist("2")
        inbox.receive(album)
        inbox.receive(artist)

        inbox.opened(album)
        assertEquals(artist, inbox.pending.value)
    }
}
