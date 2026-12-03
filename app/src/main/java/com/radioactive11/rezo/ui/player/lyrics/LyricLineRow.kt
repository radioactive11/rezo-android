package com.radioactive11.rezo.ui.player.lyrics

import android.icu.text.BreakIterator
import android.os.Build
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DoubleState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Radius
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One line of lyrics: tap to play from it, long-press for its menu ([onLongClick], when there is
 * one). Drawn the way braccato (Better Lyrics' lyrics engine) draws it, like the iPhone app's
 * LyricLineView and KaraokeRenderer:
 *
 * - Resting, the line is white at 30%, at 95% size.
 * - Once it starts, each timed word lights up letter by letter behind a soft edge that keeps pace
 *   with the word's own timing, glows, stretches a little and settles, and lifts each letter as the
 *   light reaches it. A word with no timing of its own fades in, already lit.
 * - The sung line grows to full size; once over, it fades back to resting.
 *
 * Only the drawing changes as the song plays, never the layout, so the line wraps the same whether
 * it's sung or not. A resting line is drawn once and left alone; a live one (just before, while and
 * just after it's sung) redraws itself every frame from [songMs], without recomposing anything.
 */
@Composable
internal fun LyricLineRow(
    line: KaraokeLine,
    text: String,
    stopMs: Double,
    songMs: DoubleState,
    measurer: TextMeasurer,
    style: TextStyle,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val painter = remember(line, stopMs, reduceMotion) { LinePainter(line, stopMs, reduceMotion) }
    val live by remember(line, stopMs, songMs) {
        derivedStateOf {
            val at = songMs.doubleValue + line.leadMs
            at >= line.startMs - LIVE_EARLY_MS && at < stopMs + FADE_OUT_MS
        }
    }
    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val interactions = remember { MutableInteractionSource() }

    Box(
        modifier
            .fillMaxWidth()
            .semantics { this.text = AnnotatedString(text) }
            .combinedClickable(
                interactionSource = interactions,
                // The ripple is drawn by the layer on top, clipped to rounded corners, so the
                // text's glow and lifted letters aren't clipped with it.
                indication = null,
                onClickLabel = stringResource(R.string.lyrics_play_from_line),
                onLongClick = onLongClick,
                onClick = onClick,
            ),
    ) {
        // The glow: the lit letters again, blurred, behind the line. Blurring a layer needs
        // Android 12; older phones go without.
        if (live && GLOW_SUPPORTED) {
            Spacer(
                Modifier
                    .matchParentSize()
                    .glowLayer { outset ->
                        val result = layout.value ?: return@glowLayer
                        translate(outset, outset) { with(painter) { drawLive(result, songMs.doubleValue, glow = true) } }
                    },
            )
        }
        Spacer(
            Modifier
                .fillMaxWidth()
                .measureText(measurer, text, style, layout)
                .drawBehind {
                    val result = layout.value ?: return@drawBehind
                    with(painter) {
                        // Reading songMs only while live keeps resting lines from redrawing.
                        if (live) drawLive(result, songMs.doubleValue, glow = false) else drawResting(result)
                    }
                },
        )
        Spacer(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(Radius.lg))
                .indication(interactions, LocalIndication.current),
        )
    }
}

// Lays the line out with [measurer] at the row's width and keeps the result for drawing.
private fun Modifier.measureText(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    into: MutableState<TextLayoutResult?>,
) = layout { measurable, constraints ->
    val result = measurer.measure(
        text = text,
        style = style,
        overflow = TextOverflow.Visible,
        constraints = Constraints(maxWidth = constraints.maxWidth),
        layoutDirection = layoutDirection,
        density = this,
    )
    into.value = result
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else result.size.width
    val height = result.size.height
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
}

// A layer a little bigger than the row (room for the blur to spread), blurred, that [draw] draws
// into. [draw] gets the outset, to draw the line where the row is.
private fun Modifier.glowLayer(draw: DrawScope.(outset: Float) -> Unit): Modifier {
    var outset = 0
    return this
        .layout { measurable, constraints ->
            outset = (GLOW_OUTSET_DP * density).roundToInt()
            val placeable = measurable.measure(
                Constraints.fixed(constraints.maxWidth + 2 * outset, constraints.maxHeight + 2 * outset),
            )
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-outset, -outset) }
        }
        .graphicsLayer {
            val radius = GLOW_BLUR_DP * density
            renderEffect = BlurEffect(radius, radius, TileMode.Decal)
        }
        .drawBehind { draw(outset.toFloat()) }
}

/**
 * Draws one line at a moment of the song (the iPhone app's KaraokeRenderer). The numbers are
 * braccato's (its variables.css and engine.js); sizes in em are shares of the font size.
 */
internal class LinePainter(
    private val line: KaraokeLine,
    // When the line stops being the sung one.
    private val stopMs: Double,
    private val reduceMotion: Boolean,
) {
    private var geometry: LineGeometry? = null

    // Each letter's float this frame (in pixels, and as a scale), reused from frame to frame.
    private var lifts = FloatArray(0)
    private var swells = FloatArray(0)
    private var floatLift = 0.0
    private var floatSwell = 1.0

    // A line that isn't being sung: every letter at 30%, at 95% size.
    fun DrawScope.drawResting(layout: TextLayoutResult) {
        scaled(layout, if (reduceMotion) 1f else RESTING_SCALE) { drawText(layout, color = Dim) }
    }

    // The line [songMs] into the song. [glow] draws only the glow's source: the lit letters, at
    // the glow's strength.
    fun DrawScope.drawLive(layout: TextLayoutResult, songMs: Double, glow: Boolean) {
        val at = songMs + line.leadMs
        // braccato: the sung line grows to full size, and shrinks back, over 166ms.
        val entered = CssEase.at((at - line.startMs) / SCALE_MS)
        val left = CssEase.at((at - stopMs) / SCALE_MS)
        val scale = if (reduceMotion) 1f else (RESTING_SCALE + (1 - RESTING_SCALE) * entered * (1 - left)).toFloat()
        // How much of the sung look is left as a finished line fades back to resting, 0–1.
        val fade = 1 - CssEase.at((at - stopMs) / FADE_OUT_MS)
        val exited = at >= stopMs
        scaled(layout, scale) {
            if (at < line.startMs) {
                // Nothing moves before the line starts (braccato starts its animations then).
                if (!glow) drawText(layout, color = Dim)
            } else {
                val geometry = geometryOf(layout)
                val fontSize = layout.layoutInput.style.fontSize.toPx()
                for (index in line.parts.indices) {
                    drawPart(layout, geometry, index, at, fade, exited, fontSize, glow)
                }
            }
        }
    }

    private fun DrawScope.drawPart(
        layout: TextLayoutResult,
        geometry: LineGeometry,
        index: Int,
        at: Double,
        fade: Double,
        exited: Boolean,
        fontSize: Float,
        glow: Boolean,
    ) {
        val part = line.parts[index]
        val count = geometry.boxes[index].size
        if (count == 0) return
        // Since the word started.
        val t = at - part.startMs
        val length = part.durationMs
        val timed = length > 0

        // Each letter's float, easing back to rest as a finished line fades, so the letters land
        // back on the line without a snap.
        if (lifts.size < count) {
            lifts = FloatArray(count)
            swells = FloatArray(count)
        }
        var uniform = true
        for (i in 0 until count) {
            if (reduceMotion) {
                lifts[i] = 0f
                swells[i] = 1f
            } else {
                float(i, count, length, t)
                lifts[i] = (floatLift * fade * fontSize).toFloat()
                swells[i] = (1 + (floatSwell - 1) * fade).toFloat()
            }
            if (lifts[i] != lifts[0] || swells[i] != 1f) uniform = false
        }

        // The light: a timed word's shows the moment it starts; an untimed one fades in.
        val shown = if (t < 0) 0.0 else (if (timed) 1.0 else CssEase.at(t / FADE_IN_MS)) * fade
        // How far the light's leading edge has got, counted in letters. Its soft edge runs behind
        // it, so the edge ends right where the word's time has got to. Untimed words, and every
        // word once the line is over, are lit through.
        val reach = if (timed && !exited) count * (t / length - SOFT_EDGE).coerceIn(-0.2, 1.4) else Double.POSITIVE_INFINITY
        val edge = SOFT_EDGE * count

        wobbled(geometry.words[part.group], at - part.groupStartMs, fontSize) {
            if (glow) {
                // Shrinking away over 1.2× the word, at least 1.2s.
                val glowFor = if (timed) max(length * GLOW_RATIO, GLOW_MIN_MS) else GLOW_MIN_MS
                val amount = if (exited || t < 0) 0.0 else 1 - CssEase.at(t / glowFor)
                val alpha = (GLOW_OPACITY * amount * shown).toFloat()
                if (alpha > 0.001f) drawLetters(layout, geometry, index, Color.White.copy(alpha = alpha), reach, edge, uniform)
            } else {
                // Fully lit at full strength, the light covers the resting letters entirely.
                val covered = shown >= 0.999 && reach >= count
                if (!covered) drawLetters(layout, geometry, index, Dim, null, edge, uniform)
                if (shown > 0.001) {
                    drawLetters(layout, geometry, index, Color.White.copy(alpha = shown.toFloat()), reach, edge, uniform)
                }
            }
        }
    }

    // A part's letters in [color], each moved to where its float has it and, given [reach], lit as
    // far as the light has reached it, behind its soft edge. Each letter is its own slice of the
    // laid-out text, so the text is drawn exactly as laid out (kerning, joined scripts) however
    // the letters move.
    private fun DrawScope.drawLetters(
        layout: TextLayoutResult,
        geometry: LineGeometry,
        index: Int,
        color: Color,
        reach: Double?,
        edge: Double,
        uniform: Boolean,
    ) {
        val boxes = geometry.boxes[index]
        val count = boxes.size
        // Not lit at all yet.
        if (reach != null && reach <= -edge) return
        if (uniform && (reach == null || reach >= count)) {
            // Every letter in the same place and fully drawn: the word in one go per line it's on.
            translate(0f, lifts[0]) {
                for (segment in geometry.segments[index]) {
                    clipRect(segment.left, segment.top, segment.right, segment.bottom) { drawText(layout, color = color) }
                }
            }
            return
        }
        val slices = geometry.slices[index]
        for (i in 0 until count) {
            // How much of the letter is lit, in its own widths: from not reached (-edge) to all of it (1).
            val lit = if (reach == null) 1.0 else (reach - i).coerceIn(-edge, 1.0)
            if (lit <= -edge) continue
            val box = boxes[i]
            val slice = slices[i]
            withTransform({
                translate(0f, lifts[i])
                if (swells[i] != 1f) scale(swells[i], swells[i], box.center)
            }) {
                clipRect(slice.left, slice.top, slice.right, slice.bottom) {
                    if (lit >= 1) {
                        drawText(layout, color = color)
                    } else {
                        drawText(layout, brush = softEdge(box, lit, edge, geometry.rtl[index], color))
                    }
                }
            }
        }
    }

    // The light's soft edge across a letter: lit up to `lit` of its width, fading out over `edge`.
    private fun softEdge(box: Rect, lit: Double, edge: Double, rtl: Boolean, color: Color): Brush {
        val width = box.width
        val from = (lit * width).toFloat()
        val to = ((lit + edge) * width).toFloat()
        val colors = listOf(color, color.copy(alpha = 0f))
        return if (rtl) {
            Brush.horizontalGradient(colors, startX = box.right - from, endX = box.right - to)
        } else {
            Brush.horizontalGradient(colors, startX = box.left + from, endX = box.left + to)
        }
    }

    // The line at [scale], from its start edge, halfway down.
    private inline fun DrawScope.scaled(layout: TextLayoutResult, scale: Float, block: DrawScope.() -> Unit) {
        if (scale == 1f) {
            block()
            return
        }
        val rtl = layout.layoutInput.text.isNotEmpty() && layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        val pivot = Offset(if (rtl) layout.size.width.toFloat() else 0f, layout.size.height / 2f)
        scale(scale, pivot, block)
    }

    // braccato's word wobble over 1s (on an "ease" clock): a 2.5% stretch and a 0.05em nudge,
    // peaking an eighth of the way through, settled by three quarters. A word sung in syllables
    // stretches as one.
    private inline fun DrawScope.wobbled(word: Rect, t: Double, fontSize: Float, block: DrawScope.() -> Unit) {
        if (reduceMotion || t <= 0) {
            block()
            return
        }
        val clock = CssEase.at(min(t / WOBBLE_MS, 1.0))
        val k = when {
            clock < 0.125 -> clock / 0.125
            clock < 0.75 -> 1 - CssEaseInOut.at((clock - 0.125) / 0.625)
            else -> 0.0
        }
        if (k == 0.0) {
            block()
            return
        }
        withTransform({
            translate((0.05 * k * fontSize).toFloat(), 0f)
            scale((1 + 0.025 * k).toFloat(), 1f, word.center)
        }, block)
    }

    // Where letter [index] of a word's [count] is in its float, [t] ms into the word (braccato's
    // planLetterWave), into floatLift (em) and floatSwell. Each letter rises 0.05em and settles
    // 0.02em up, cresting the moment the light has lit all of it. When the light crosses a letter
    // quicker than the float takes to rise, the letter starts rising before the light gets there
    // (on a short word, before the word itself starts); when slower, it starts as the light touches
    // it and rises more slowly. A word with no timing floats all its letters at once. A word held
    // over 1.5s also swells as its letters rise.
    private fun float(index: Int, count: Int, length: Double, t: Double) {
        val rise = FLOAT_MS * CREST
        var start = 0.0
        var duration = FLOAT_MS
        if (length > 0) {
            val touched = length * index / count
            val lit = touched + max(length * (1.0 / count + SOFT_EDGE), 1.0)
            if (lit - rise > touched) {
                start = touched
                duration = (lit - touched) / CREST
            } else {
                start = lit - rise
            }
        }
        val progress = (t - start) / duration
        val peak = if (length > LONG_WORD_MS) SWELL else 1.0
        when {
            progress <= 0 -> {
                floatLift = 0.0
                floatSwell = 1.0
            }
            progress < CREST -> {
                val k = CssEaseInOut.at(progress / CREST)
                floatLift = FLOAT_HEIGHT * k
                floatSwell = 1 + (peak - 1) * k
            }
            progress < 1 -> {
                val k = CssEaseOut.at((progress - CREST) / (1 - CREST))
                floatLift = FLOAT_HEIGHT + (REST_HEIGHT - FLOAT_HEIGHT) * k
                floatSwell = peak + (1 - peak) * k
            }
            else -> {
                floatLift = REST_HEIGHT
                floatSwell = 1.0
            }
        }
    }

    private fun geometryOf(layout: TextLayoutResult): LineGeometry =
        geometry?.takeIf { it.layout === layout } ?: LineGeometry(layout, line).also { geometry = it }
}

/**
 * Where each timed part's letters sit in a laid-out line, worked out the first time the line is
 * sung. A "letter" is what a reader sees as one (a grapheme cluster: "é", an emoji, a Devanagari
 * syllable).
 */
private class LineGeometry(val layout: TextLayoutResult, line: KaraokeLine) {
    // Per part, each letter's box: its advance across, its line's height.
    val boxes: Array<Array<Rect>>

    // Per part, the slice of the text drawn for each letter: its box, reaching up above the first
    // line and down below the last (room to lift), and a little into the spaces around the word
    // (room for letters that overhang their advance). Slices never overlap, so nothing is drawn twice.
    val slices: Array<Array<Rect>>

    // Per part, its slices joined, one per line it's on, for drawing it in one go.
    val segments: Array<List<Rect>>

    // Per part, whether it reads right to left.
    val rtl: BooleanArray

    // Per word on screen, its box (several timed syllables can make one word).
    val words: Array<Rect>

    init {
        val fontSize = layout.layoutInput.let { with(it.density) { it.style.fontSize.toPx() } }
        val lastLine = layout.lineCount - 1
        val padding = fontSize
        val overhang = fontSize * OVERHANG_EM
        val parts = line.parts
        val boxes = arrayOfNulls<Array<Rect>>(parts.size)
        val slices = arrayOfNulls<Array<Rect>>(parts.size)
        val segments = arrayOfNulls<List<Rect>>(parts.size)
        val rtl = BooleanArray(parts.size)
        val words = arrayOfNulls<Rect>(line.groupCount)
        val textLength = layout.layoutInput.text.length

        var offset = 0
        for (piece in line.pieces) {
            val index = piece.part
            if (index != null && offset + piece.text.length <= textLength) {
                val letterBoxes = mutableListOf<Rect>()
                val letterSlices = mutableListOf<Rect>()
                val letterLines = mutableListOf<Int>()
                val clusters = BreakIterator.getCharacterInstance().apply { setText(piece.text) }
                var start = clusters.first()
                var end = clusters.next()
                while (end != BreakIterator.DONE) {
                    var box = layout.getBoundingBox(offset + start)
                    for (o in start + 1 until end) box = box.union(layout.getBoundingBox(offset + o))
                    val lineIndex = layout.getLineForOffset(offset + start)
                    val top = layout.getLineTop(lineIndex)
                    val bottom = layout.getLineBottom(lineIndex)
                    letterBoxes += Rect(box.left, top, box.right, bottom)
                    letterSlices += Rect(
                        box.left,
                        if (lineIndex == 0) top - padding else top,
                        box.right,
                        if (lineIndex == lastLine) bottom + padding else bottom,
                    )
                    letterLines += lineIndex
                    start = end
                    end = clusters.next()
                }
                // Reach into the spaces at the word's ends (not between syllables of one word).
                val part = parts[index]
                val firstOfWord = index == 0 || parts[index - 1].group != part.group
                val lastOfWord = index == parts.lastIndex || parts[index + 1].group != part.group
                if (letterSlices.isNotEmpty()) {
                    if (firstOfWord) letterSlices[0] = letterSlices[0].let { it.copy(left = it.left - overhang) }
                    if (lastOfWord) letterSlices[letterSlices.lastIndex] = letterSlices.last().let { it.copy(right = it.right + overhang) }
                }
                boxes[index] = letterBoxes.toTypedArray()
                slices[index] = letterSlices.toTypedArray()
                segments[index] = letterSlices.indices.groupBy { letterLines[it] }.values.map { onLine ->
                    onLine.map { letterSlices[it] }.reduce(Rect::union)
                }
                rtl[index] = layout.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl
                val wordBox = letterBoxes.reduceOrNull(Rect::union)
                if (wordBox != null) words[part.group] = words[part.group]?.union(wordBox) ?: wordBox
            }
            offset += piece.text.length
        }
        this.boxes = Array(parts.size) { boxes[it] ?: emptyArray() }
        this.slices = Array(parts.size) { slices[it] ?: emptyArray() }
        this.segments = Array(parts.size) { segments[it] ?: emptyList() }
        this.rtl = rtl
        this.words = Array(line.groupCount) { words[it] ?: Rect.Zero }
    }
}

private fun Rect.union(other: Rect) =
    Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))

// braccato's look.
private val Dim = Color.White.copy(alpha = 0.3f)
private const val RESTING_SCALE = 0.95f
private const val SCALE_MS = 166.0

// How long a finished line takes to fade back to resting.
internal const val FADE_OUT_MS = 500.0

// A line starts redrawing every frame this long before it's sung, so it's never late.
internal const val LIVE_EARLY_MS = 300.0

// A word with no timing of its own fades in over this long.
private const val FADE_IN_MS = 330.0

// The light's soft edge, as a share of the word.
private const val SOFT_EDGE = 0.1

// The glow: white at 50%, shrinking away over 1.2× the word, at least 1.2s. braccato's is 0.8rem
// at its 3rem type (about 8.5dp here); the blur is a little softer than that.
private const val GLOW_OPACITY = 0.5
private const val GLOW_RATIO = 1.2
private const val GLOW_MIN_MS = 1200.0
private const val GLOW_BLUR_DP = 8f
private const val GLOW_OUTSET_DP = 24f
private val GLOW_SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

// Each letter's float: up 0.05em 40% of the way through, then down to rest 0.02em up.
private const val FLOAT_MS = 900.0
private const val CREST = 0.4
private const val FLOAT_HEIGHT = -0.05
private const val REST_HEIGHT = -0.02

// Words held longer than this swell as their letters float.
private const val LONG_WORD_MS = 1500.0
private const val SWELL = 1.11

// The word's stretch-and-settle.
private const val WOBBLE_MS = 1000.0

// How far a word's slices reach into the spaces around it.
private const val OVERHANG_EM = 0.1f
