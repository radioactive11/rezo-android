package com.radioactive11.rezo.ui.player.lyrics

import com.radioactive11.rezo.data.model.LyricLine
import com.radioactive11.rezo.data.model.LyricWord

// Made-up lyrics for previews and screenshot tests: the handoff prototype's "Saltwater Letters",
// timed like the server's: a 12s intro, two long instrumental breaks, and word timing on most
// lines (a few are timed by line only, as many songs are).
internal object LyricsSamples {
    // Seconds each line starts, its text, and whether it has word timing. A line ends just before
    // the next starts, or after 4s before a break.
    private val script = listOf(
        Triple(12.0, "Salt on the window, ink on my hands", true),
        Triple(17.0, "I wrote you a letter in the shape of the sand", true),
        Triple(23.0, "Every wave took a word back out to the sea", true),
        Triple(29.0, "Now the tide keeps reading it back to me", true),
        // A break from 33s to 41s.
        Triple(41.0, "So I fold up the morning", false),
        Triple(45.0, "and I send it your way", false),
        Triple(49.0, "Saltwater letters", true),
        Triple(52.0, "Nothing I couldn’t say", true),
        Triple(56.0, "Paper boats on a Sunday", true),
        Triple(60.0, "sinking slow by the pier", true),
        Triple(64.0, "Saltwater letters", true),
        Triple(68.0, "Wish you were here", true),
        // A break from 72s to 82s.
        Triple(82.0, "The ferry horn sounds like your name in the fog", true),
        Triple(88.0, "I count the lights on the far side, I lose them, I’m lost", true),
        Triple(95.0, "You said the ocean remembers whatever we drop", true),
        Triple(101.0, "So I keep dropping words and they never stop", true),
    )

    private val breaksAfter = setOf(29.0, 68.0)

    val lines: List<LyricLine> = script.mapIndexed { i, (startSec, text, wordTimed) ->
        val startMs = startSec * 1000
        val next = script.getOrNull(i + 1)?.first
        val endMs = when {
            next == null || startSec in breaksAfter -> startMs + 4_000
            else -> next * 1000 - 250
        }
        LyricLine(text, startMs, endMs, if (wordTimed) words(text, startMs, endMs) else null)
    }

    // The line's time shared out over its words by letter count, as a singer roughly would.
    private fun words(text: String, startMs: Double, endMs: Double): List<LyricWord> {
        val words = text.split(' ')
        val letters = words.sumOf { it.length }.toDouble()
        var at = startMs
        return words.map { word ->
            val length = (endMs - startMs) * word.length / letters
            LyricWord(word, at, at + length).also { at += length }
        }
    }

    // Moments to show (milliseconds into the song).
    // Before the first line: in the intro, the break dots part lit.
    const val INTRO_MS = 6_000.0

    // Partway through "I wrote you a letter in the shape of the sand", mid-word.
    const val MID_LINE_MS = 19_000.0

    // Just before "I wrote you a letter…" is due, when the lyrics start moving to it.
    const val BEFORE_SECOND_LINE_MS = 15_000.0

    // In the break after "Now the tide keeps reading it back to me".
    const val BREAK_MS = 36_500.0

    // Partway through "So I fold up the morning", which has no word timing.
    const val LINE_TIMED_MS = 41_250.0

    // Later on, for scrolling away from it.
    const val LATER_MS = 61_500.0
}
