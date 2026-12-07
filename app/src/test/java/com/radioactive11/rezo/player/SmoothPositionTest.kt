package com.radioactive11.rezo.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothPositionTest {
    private val frameNanos = 16_666_667L

    // ExoPlayer as seen on a OnePlus 5: its number moves on only every 250ms.
    private fun coarse(realMs: Double) = (realMs / 250).toLong() * 250

    @Test
    fun movesEveryFrameWhileExoPlayerHoldsStill() {
        val smooth = SmoothPosition()
        var last = smooth.at(10_000, playing = true, speed = 1f, nowNanos = 0)
        for (frame in 1..60) {
            val now = frame * frameNanos
            val shown = smooth.at(coarse(10_000 + now / 1e6), playing = true, speed = 1f, nowNanos = now)
            val step = shown - last
            // About one frame's worth every frame: no standing still, no jumps.
            assertTrue("frame $frame stepped $step ms", step in 10.0..25.0)
            last = shown
        }
        // And still with the music after a second.
        assertEquals(11_000.0, last, 30.0)
    }

    @Test
    fun takesASeekAtOnce() {
        val smooth = SmoothPosition()
        smooth.at(10_000, playing = true, speed = 1f, nowNanos = 0)
        val shown = smooth.at(60_000, playing = true, speed = 1f, nowNanos = frameNanos)
        assertEquals(60_000.0, shown, 0.001)
    }

    @Test
    fun pausedIsExoPlayersNumber() {
        val smooth = SmoothPosition()
        smooth.at(10_000, playing = true, speed = 1f, nowNanos = 0)
        assertEquals(10_100.0, smooth.at(10_100, playing = false, speed = 1f, nowNanos = 500_000_000), 0.001)
    }

    @Test
    fun neverGoesBackWhileStillPlaying() {
        val smooth = SmoothPosition()
        var last = smooth.at(10_000, playing = true, speed = 1f, nowNanos = 0)
        // ExoPlayer's number comes in a little behind.
        for (frame in 1..30) {
            val shown = smooth.at(9_900, playing = true, speed = 1f, nowNanos = frame * frameNanos)
            assertTrue(shown >= last)
            last = shown
        }
    }
}
