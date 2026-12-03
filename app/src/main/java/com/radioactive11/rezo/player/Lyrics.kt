package com.radioactive11.rezo.player

import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface LyricsState {
    data object Loading : LyricsState

    // The song has none, or they couldn't load.
    data object Unavailable : LyricsState

    // Timed lines (and, often, timed words), in order.
    data class Ready(val lines: List<LyricLine>) : LyricsState
}

// Loads a song's lyrics (GET /api/v1/tracks/lyrics), once per song per session (rezo-web's
// useLyrics, the iPhone app's LyricsLoader). Blank lines are dropped.
internal class LyricsLoader(private val api: RezoApi) {
    private val cache = mutableMapOf<String, List<LyricLine>>()

    suspend fun load(amId: String): LyricsState = withContext(Dispatchers.Main.immediate) {
        cache[amId]?.let { return@withContext state(it) }
        try {
            val found = api.lyrics(amId).filter { it.text.isNotBlank() }
            cache[amId] = found
            state(found)
        } catch (_: ApiError) {
            LyricsState.Unavailable
        }
    }

    private fun state(lines: List<LyricLine>) = if (lines.isEmpty()) LyricsState.Unavailable else LyricsState.Ready(lines)
}

// Where the song is within the lyrics (rezo-web's lib/player/lyrics.ts, the iPhone app's
// LyricMoment). Lines are known by their index (choruses repeat the same text). A line is sung
// while startMs <= t < endMs.
sealed interface LyricMoment {
    data object None : LyricMoment

    // Instrumental: a long intro before the first line, or a long pause between lines. `progress`
    // (0–1) is how far through the pause it is.
    data class Gap(val progress: Double, val nextIndex: Int) : LyricMoment

    data class Line(val index: Int, val phase: Phase, val progress: Double) : LyricMoment

    enum class Phase {
        // Before the first line, after a short intro: on screen, not filling yet.
        UPCOMING,

        // Being sung: fills with `progress`.
        ACTIVE,

        // Over, with the next line coming soon: stays up, fully filled.
        HELD,

        // The last line is over.
        ENDED,
    }

    companion object {
        // Pauses at least this long show the break dots; shorter ones keep the previous line up.
        const val GAP_MIN_MS = 3000.0

        // The moment at `ms` milliseconds into the song.
        fun at(ms: Double, lines: List<LyricLine>): LyricMoment {
            val first = lines.firstOrNull() ?: return None
            if (ms < first.startMs) {
                return if (first.startMs >= GAP_MIN_MS) {
                    Gap(clamp(ms / first.startMs), nextIndex = 0)
                } else {
                    Line(0, Phase.UPCOMING, 0.0)
                }
            }

            // The last line that has started.
            val index = lines.indexOfLast { it.startMs <= ms }.coerceAtLeast(0)
            val line = lines[index]
            if (ms < line.endMs) return Line(index, Phase.ACTIVE, spanProgress(line.startMs, line.endMs, ms))

            // The line is over (or had no length).
            if (index + 1 >= lines.size) return Line(index, Phase.ENDED, 1.0)
            val next = lines[index + 1]
            val pauseFrom = maxOf(line.startMs, line.endMs)
            val pause = next.startMs - pauseFrom
            if (pause >= GAP_MIN_MS) return Gap(clamp((ms - pauseFrom) / pause), nextIndex = index + 1)
            return Line(index, Phase.HELD, 1.0)
        }

        // How much of a timed span (a line, or a word) has been sung, 0–1. A span with no length
        // counts as sung the moment it starts.
        fun spanProgress(start: Double, end: Double, ms: Double): Double {
            if (ms < start) return 0.0
            return if (end > start) clamp((ms - start) / (end - start)) else 1.0
        }

        private fun clamp(value: Double) = value.coerceIn(0.0, 1.0)
    }
}
