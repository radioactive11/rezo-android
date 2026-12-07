package com.radioactive11.rezo.player

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

/**
 * How far into the song it is, moving smoothly between ExoPlayer's own updates.
 *
 * ExoPlayer refreshes its position only every so often (about every 250ms on a OnePlus 5) and gives
 * the same number in between. Read on every frame, that left the lyrics standing still for a
 * quarter of a second, then jumping. So while the music plays, this runs its own clock from the
 * time that has passed, and eases it toward ExoPlayer's each time ExoPlayer has a new number. A
 * seek, a new song, or a pause takes ExoPlayer's number as it is.
 */
internal class SmoothPosition {
    // ExoPlayer's last number, and when it was first seen.
    private var reportedMs = 0L
    private var reportedAtNanos = 0L

    // What was last given out, and when.
    private var shownMs = 0.0
    private var shownAtNanos = 0L
    private var running = false

    // Next time, take ExoPlayer's number as it is (after a seek).
    fun reset() {
        running = false
    }

    /**
     * Where the song is at [nowNanos] (a steady clock), given ExoPlayer's [reportedMs]. While not
     * [playing] (paused, loading), that's [reportedMs] itself.
     */
    fun at(reportedMs: Long, playing: Boolean, speed: Float, nowNanos: Long): Double {
        if (!playing) {
            running = false
            return reportedMs.toDouble()
        }
        if (!running || reportedMs != this.reportedMs) {
            this.reportedMs = reportedMs
            reportedAtNanos = nowNanos
        }
        // Where ExoPlayer's number has got to by now.
        val target = reportedMs + (nowNanos - reportedAtNanos) / NANOS_PER_MS * speed
        if (!running) {
            running = true
            return show(target, nowNanos)
        }
        val elapsedMs = (nowNanos - shownAtNanos) / NANOS_PER_MS
        val predicted = shownMs + elapsedMs * speed
        val off = target - predicted
        if (abs(off) > SNAP_MS) return show(target, nowNanos)
        // Close the gap a little each frame, never going backwards while the music plays.
        val eased = predicted + off * (1 - exp(-elapsedMs / EASE_MS))
        return show(max(eased, shownMs), nowNanos)
    }

    private fun show(ms: Double, nowNanos: Long): Double {
        shownMs = ms
        shownAtNanos = nowNanos
        return ms
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0

        // Further off than this (a seek, a new song) and it jumps to ExoPlayer's number.
        const val SNAP_MS = 250.0

        // How quickly a small gap closes: about two thirds of it in this long.
        const val EASE_MS = 200.0
    }
}
