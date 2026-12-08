package com.radioactive11.rezo.player

import com.radioactive11.rezo.data.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayQueueTest {
    private fun song(n: Int) = Track(id = "$n", title = "Song $n", artist = "Artist", image = "")

    private val QueueItem.n get() = track.title.removePrefix("Song ")

    private fun List<QueueItem>.ns() = map { it.n }

    @Test
    fun tappingAPlayedSongGoesBackToIt() {
        val queue = PlayQueue()
        queue.play((1..5).map(::song), 0, "Mix")
        repeat(3) { queue.advance() }
        // Played 1, 2, 3; 4 is on; 5 is left.
        assertEquals(listOf("1", "2", "3"), queue.history.ns())

        val item = queue.jumpToPlayed(queue.history[1].id)

        assertEquals("2", item?.n)
        assertEquals("2", queue.nowPlaying?.n)
        assertEquals(listOf("1"), queue.history.ns())
        // The ones played after it come back next, in the order they played.
        assertEquals(listOf("3", "4"), queue.upNext.ns())
        assertEquals(listOf("5"), queue.remaining.ns())
    }

    @Test
    fun autoplaySongsGoBackToTheSuggestions() {
        val queue = PlayQueue()
        queue.play(listOf(song(1)), 0, "Single")
        queue.addSuggestions(listOf(song(2), song(3)))
        queue.advance()
        // Played 1; 2 (autoplay's) is on; 3 is suggested.

        queue.jumpToPlayed(queue.history[0].id)

        assertEquals("1", queue.nowPlaying?.n)
        assertEquals(emptyList<String>(), queue.upNext.ns())
        assertEquals(listOf("2", "3"), queue.suggested.ns())
    }

    @Test
    fun anUnknownSongChangesNothing() {
        val queue = PlayQueue()
        queue.play((1..3).map(::song), 0, "Mix")
        queue.advance()

        assertNull(queue.jumpToPlayed("nope"))
        assertEquals("2", queue.nowPlaying?.n)
        assertEquals(listOf("1"), queue.history.ns())
    }
}
