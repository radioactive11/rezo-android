package com.radioactive11.rezo.ui.player.lyrics

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import com.radioactive11.rezo.data.model.LyricLine
import com.radioactive11.rezo.player.LyricMoment
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

// The timing side of the lyrics, ported from the iPhone app's Player/LyricsView.swift, which takes
// its numbers from Better Lyrics (braccato, the lyrics engine rezo-web's desktop player uses).
// Nothing here draws; LyricLineRow and LyricsList use it.

// Everything about a song's lyrics that stays the same as it plays, worked out once per song.
@Immutable
internal class PreparedLyrics(val lines: List<LyricLine>) {
    val karaoke: List<KaraokeLine> = lines.map(::KaraokeLine)
    val rows: List<LyricRow> = LyricRow.rows(lines)
    val times = RowTimes(rows, lines)

    // When each line stops being the one sung.
    val stops: DoubleArray = lineStops(lines)

    // How far ahead of the audio the lyrics run, which reads as in time (Better Lyrics' timing
    // offset): more for word-timed songs.
    val leadMs: Double = karaoke.maxOfOrNull { it.leadMs } ?: KaraokeLine.LINE_TIMED_LEAD_MS

    // When each line stops being the one sung: when the next starts, or, before an instrumental
    // break, when it ends.
    private fun lineStops(lines: List<LyricLine>) = DoubleArray(lines.size) { index ->
        val pauseFrom = max(lines[index].startMs, lines[index].endMs)
        if (index + 1 >= lines.size) return@DoubleArray pauseFrom
        val next = lines[index + 1].startMs
        if (next - pauseFrom >= LyricMoment.GAP_MIN_MS) pauseFrom else next
    }
}

/**
 * A line of lyrics cut into words the way rezo-web hands it to braccato and braccato cuts it. With
 * word timing, each timed word (or syllable) takes the spaces and punctuation after it (anything
 * before the first goes with the first), and is then split at its spaces, its time shared by letter
 * count. Without it, each word lights up 50ms after the one before, from the line's start.
 * Syllables with no space between them ("al" "lll" "one") make one word on screen.
 *
 * The pieces, put together, are exactly the line's text.
 */
@Immutable
internal class KaraokeLine(line: LyricLine) {
    // A run of the text: a timed part (`part` is its index in `parts`), or spaces (`part` is null).
    class Piece(val text: String, val part: Int?)

    class Part(
        val startMs: Double,
        // 0 for a word with no timing of its own.
        val durationMs: Double,
        // Which word on screen it's in, and when that word starts.
        val group: Int,
        val groupStartMs: Double,
    )

    val pieces: List<Piece>
    val parts: List<Part>

    // How many words on screen.
    val groupCount: Int

    // When the line (or its first word, if earlier) starts.
    val startMs: Double

    // How far ahead of the audio the highlight runs, which reads as in time (Better Lyrics' timing
    // offsets): more for word-timed lines, less for line-timed ones.
    val leadMs: Double

    init {
        val wordTimed = wordTimed(line)
        leadMs = if (wordTimed == null) LINE_TIMED_LEAD_MS else WORD_TIMED_LEAD_MS

        val pieces = mutableListOf<Piece>()
        val parts = mutableListOf<Part>()
        // The word on screen being built, and when it started (null between words).
        var group = 0
        var groupStart: Double? = null
        for (span in wordTimed ?: lineTimed(line)) {
            val tokens = tokens(span.text)
            // Letters as JavaScript counts them (UTF-16), so the times match the web's.
            val letters = tokens.filter { !it.isSpace }.sumOf { it.text.length }
            var cursor = 0
            for (token in tokens) {
                if (token.isSpace) {
                    pieces += Piece(token.text, null)
                    if (groupStart != null) {
                        group += 1
                        groupStart = null
                    }
                    continue
                }
                val size = token.text.length
                val start = span.startMs + roundHalfUp(span.durationMs * cursor / letters)
                val end = span.startMs + roundHalfUp(span.durationMs * (cursor + size) / letters)
                cursor += size
                val wordStart = groupStart ?: start
                groupStart = wordStart
                pieces += Piece(token.text, parts.size)
                parts += Part(start, end - start, group, wordStart)
            }
        }
        this.pieces = pieces
        this.parts = parts
        groupCount = parts.lastOrNull()?.let { it.group + 1 } ?: 0
        startMs = min(line.startMs, parts.firstOrNull()?.startMs ?: line.startMs)
    }

    // A timed stretch of the line's text.
    private class Span(var text: String, val startMs: Double, val durationMs: Double)

    private class Token(var text: String, val isSpace: Boolean)

    companion object {
        const val WORD_TIMED_LEAD_MS = 150.0
        const val LINE_TIMED_LEAD_MS = 115.0

        // braccato: without word timing, each word lights up this long after the one before.
        private const val WORD_STAGGER_MS = 50.0

        // rezo-web's wordParts (lib/player/braccato.ts). Null when the line has no word timing or
        // the words don't match its text.
        private fun wordTimed(line: LyricLine): List<Span>? {
            val text = line.text
            val words = line.words?.filter { it.text.trimSpaces().isNotEmpty() }
            if (words.isNullOrEmpty()) return null

            val spans = mutableListOf<Span>()
            var cursor = 0
            for (word in words) {
                val wordText = word.text.trimSpaces()
                val found = text.indexOf(wordText, cursor)
                if (found < 0) return null
                val between = text.substring(cursor, found)
                val durationMs = max(0.0, word.endMs - word.startMs)
                if (spans.isEmpty()) {
                    // Before the first word it goes with the first one.
                    spans += Span(between + wordText, word.startMs, durationMs)
                } else {
                    spans.last().text += between
                    spans += Span(wordText, word.startMs, durationMs)
                }
                cursor = found + wordText.length
            }
            spans.last().text += text.substring(cursor)
            return spans
        }

        // braccato's buildLineSyncedParts: every word untimed, each 50ms after the one before.
        private fun lineTimed(line: LyricLine): List<Span> {
            var index = 0
            return tokens(line.text).map { token ->
                val span = Span(token.text, line.startMs + WORD_STAGGER_MS * index, 0.0)
                if (!token.isSpace) index += 1
                span
            }
        }

        // The text cut into runs of spaces and runs of everything else.
        private fun tokens(text: String): List<Token> {
            val tokens = mutableListOf<Token>()
            for (character in text) {
                val isSpace = character.isWhitespace()
                val last = tokens.lastOrNull()
                if (last != null && last.isSpace == isSpace) {
                    last.text += character
                } else {
                    tokens += Token(character.toString(), isSpace)
                }
            }
            return tokens
        }

        // Swift's trimmingCharacters(in: .whitespaces): spaces and tabs, not line breaks.
        private fun String.trimSpaces() = trim { it == '\t' || Character.getType(it) == Character.SPACE_SEPARATOR.toInt() }

        // Swift's rounded() (halves away from zero; the times here are never negative).
        private fun roundHalfUp(value: Double) = floor(value + 0.5)
    }
}

/** A row of the lyrics: a line, or the instrumental break before line [next]. */
internal sealed interface LyricRow {
    data class Line(val index: Int) : LyricRow

    data class Gap(val next: Int) : LyricRow

    companion object {
        // Every line, plus a row for each instrumental break (a long intro, or a long pause between
        // lines): the places LyricMoment reports a gap.
        fun rows(lines: List<LyricLine>): List<LyricRow> {
            val rows = mutableListOf<LyricRow>()
            lines.forEachIndexed { i, line ->
                val pauseFrom = if (i == 0) 0.0 else max(lines[i - 1].startMs, lines[i - 1].endMs)
                if (line.startMs - pauseFrom >= LyricMoment.GAP_MIN_MS) rows += Gap(i)
                rows += Line(i)
            }
            return rows
        }

        fun current(moment: LyricMoment): LyricRow? = when (moment) {
            LyricMoment.None -> null
            is LyricMoment.Gap -> Gap(moment.nextIndex)
            is LyricMoment.Line -> Line(moment.index)
        }

        fun gapProgress(moment: LyricMoment, next: Int): Double =
            if (moment is LyricMoment.Gap && moment.nextIndex == next) moment.progress else 0.0
    }
}

/** When each row is sung, and which rows move together, for following the song. */
@Immutable
internal class RowTimes(rows: List<LyricRow>, lines: List<LyricLine>) {
    val start = DoubleArray(rows.size)
    val end = DoubleArray(rows.size)

    // For each row, the first row of the group it moves with.
    private val groupStart = IntArray(rows.size)

    init {
        rows.forEachIndexed { i, row ->
            when (row) {
                is LyricRow.Line -> {
                    start[i] = lines[row.index].startMs
                    end[i] = max(lines[row.index].startMs, lines[row.index].endMs)
                }
                // From the end of the line before (or the start of the song) to the next line.
                is LyricRow.Gap -> {
                    val next = row.next
                    start[i] = if (next == 0) 0.0 else max(lines[next - 1].startMs, lines[next - 1].endMs)
                    end[i] = lines[next].startMs
                }
            }
        }
        for (i in start.indices) {
            val first = if (i > 0) groupStart[i - 1] else -1
            groupStart[i] = if (first >= 0 && start[i] - start[first] <= LOOK_AHEAD_MS) first else i
        }
    }

    // The group whose move is due: the one with the latest row that's started (-1 before any).
    fun group(ms: Double): Int {
        for (i in start.indices.reversed()) if (start[i] <= ms) return groupStart[i]
        return -1
    }

    // The rows being sung: started, or due within the look-ahead, and not over yet (a row lasts
    // until the next one starts, or longer if it's still going).
    fun active(ms: Double): List<Int> {
        val rows = mutableListOf<Int>()
        for (i in start.indices) {
            if (ms < start[i] - LOOK_AHEAD_MS) continue
            val next = if (i + 1 < start.size) start[i + 1] else Double.POSITIVE_INFINITY
            if (ms < next || ms < end[i]) rows += i
        }
        return rows.ifEmpty { listOf(0) }
    }

    // The row the singer is on: the latest one still being sung, else the latest started.
    fun anchor(rows: List<Int>, ms: Double): Int =
        rows.lastOrNull { start[it] <= ms && ms < end[it] }
            ?: rows.lastOrNull { start[it] <= ms }
            ?: rows[0]

    private companion object {
        // Better Lyrics: a row due within this long of another counts as being sung along with it.
        const val LOOK_AHEAD_MS = 540.0
    }
}

/**
 * One move of the lyrics, as Better Lyrics does it: each row starts [delta] pixels from its new
 * place and lets go of it along one curve that starts slowly, rushes, and settles, the ones further
 * from [row] a little slower (750ms, plus a little for each row away). Several can run at once; a
 * row is offset by their sum.
 */
internal class Glide(val delta: Float, val row: Int) {
    // Set on the first frame that draws it, so it starts exactly when the list jumps.
    var startNanos = UNSET

    fun offset(index: Int, nowNanos: Long): Float {
        if (startNanos == UNSET) return delta
        val elapsed = (nowNanos - startNanos) / 1e9
        if (elapsed <= 0) return delta
        val distance = index - row
        // Rows the lyrics are moving towards ("below" in Better Lyrics) take longer than the ones
        // they leave behind.
        val ahead = distance == 0 || (distance > 0) == (delta > 0)
        val length = duration(min(abs(distance), FURTHEST), ahead)
        if (elapsed >= length) return 0f
        return delta * (1 - Curve.at(elapsed / length)).toFloat()
    }

    fun isDone(nowNanos: Long) = startNanos != UNSET && (nowNanos - startNanos) / 1e9 >= LONGEST

    companion object {
        const val UNSET = Long.MIN_VALUE
        private val Curve = CubicBezierEasing(0.86f, 0f, 0.2f, 1f)

        // Rows further than this are off screen; they finish with the furthest one on it.
        private const val FURTHEST = 12
        private val LONGEST = duration(FURTHEST, ahead = true)

        // Seconds, from Better Lyrics' --blyrics-line-scroll-below-duration and -above-duration.
        private fun duration(distance: Int, ahead: Boolean): Double {
            val lines = distance.toDouble()
            return if (ahead) {
                0.75 + ln(lines + 2) * 0.08 + (lines + 1) * 0.02
            } else {
                0.75 + min(lines, 6.0) * 0.02
            }
        }
    }
}

// CSS timing curves braccato uses: "ease", "ease-in-out" and "ease-out".
internal val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
internal val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
internal val CssEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

// How far along a motion is (0–1) at a point of its time, 0 before it starts and 1 after it ends.
internal fun CubicBezierEasing.at(x: Double): Double = when {
    x <= 0 -> 0.0
    x >= 1 -> 1.0
    else -> transform(x.toFloat()).toDouble()
}
