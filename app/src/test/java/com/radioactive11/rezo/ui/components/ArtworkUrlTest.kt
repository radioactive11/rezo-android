package com.radioactive11.rezo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

// Image links at a size (the iPhone app's Artwork.url rules) and song lengths.
class ArtworkUrlTest {
    @Test
    fun rezoMediaLinksTakeTheSizeOnTheEnd() {
        assertEquals("https://content.rezonance.in/i/ab-12/300", ArtworkUrl.at("https://content.rezonance.in/i/ab-12", 300))
        assertEquals("https://content.rezonance.in/i/ab-12/300", ArtworkUrl.at("https://content.rezonance.in/i/ab-12/1000", 300))
    }

    @Test
    fun appleLinksHaveTheSizeInTheFileName() {
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music/x/y/150x150bb.jpg",
            ArtworkUrl.at("https://is1-ssl.mzstatic.com/image/thumb/Music/x/y/500x500bb.jpg", 150),
        )
    }

    @Test
    fun otherLinksAreUsedAsTheyAre() {
        assertEquals("https://example.com/cover.png", ArtworkUrl.at("https://example.com/cover.png", 150))
        assertNull(ArtworkUrl.at("", 150))
        assertNull(ArtworkUrl.at(null, 150))
    }

    @Test
    fun sizesRoundUpToAStepAndStopAtTheMaximum() {
        assertEquals(150, ArtworkUrl.pixelsFor(126))
        assertEquals(150, ArtworkUrl.pixelsFor(144))
        assertEquals(ArtworkUrl.MAX_PIXELS, ArtworkUrl.pixelsFor(4000))
    }

    @Test
    fun durationsReadLikeTheIPhoneApp() {
        assertEquals("3:28", formatDuration(208_000, Locale.US))
        assertEquals("0:05", formatDuration(5_400, Locale.US))
        assertEquals("1:02:05", formatDuration(3_725_000, Locale.US))
    }
}
