package com.radioactive11.rezo.ui.player.lyrics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DoubleState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.player.LyricMoment
import com.radioactive11.rezo.player.LyricsState
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.LyricMenuLine
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing
import com.radioactive11.rezo.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The current song's lyrics, synced to the music, inside Now Playing (the iPhone app's
 * Player/LyricsView.swift). It reads the player's lyrics, song and position itself, and fills the
 * space Now Playing gives it with [modifier]. Its background is see-through: it's drawn over the
 * blurred, darkened cover. It keeps its own 24dp side margins, so give it the full width.
 */
@Composable
fun LyricsView(modifier: Modifier = Modifier) {
    // Previews and screenshot tests have no player.
    if (LocalInspectionMode.current) {
        LyricsContent(LyricsState.Loading, positionMs = { 0.0 }, playing = false, onSeek = {}, modifier = modifier)
        return
    }
    val player = AppGraph.player
    // Lyrics load only while this is on screen.
    val lyrics by player.currentLyrics.collectAsStateWithLifecycle(LyricsState.Loading)
    val state by player.state.collectAsStateWithLifecycle()
    val menus = LocalItemMenus.current
    LyricsContent(
        state = lyrics,
        positionMs = { player.currentPositionSec() * 1000 },
        playing = state.isPlaying,
        onSeek = player::seek,
        modifier = modifier,
        // Handoff 11's "Lyric line" menu: Share, Copy, Play from here.
        onLineLongPress = { index, playFromHere ->
            val line = (lyrics as? LyricsState.Ready)?.lines?.getOrNull(index)
            val track = state.track
            if (line != null && track != null) menus.open(MenuSubject.Lyric(LyricMenuLine(line.text, track, playFromHere)))
        },
    )
}

/**
 * The lyrics as [state] has them: loading, not available, or the lines, following the song
 * [positionMs] (milliseconds; called every frame while [playing], and a few times a second while
 * paused, to catch a seek). Tapping a line calls [onSeek] with its start in seconds. Long-pressing
 * one calls [onLineLongPress] with its index and a "play from here" action, when given.
 */
@Composable
fun LyricsContent(
    state: LyricsState,
    positionMs: () -> Double,
    playing: Boolean,
    onSeek: (seconds: Double) -> Unit,
    modifier: Modifier = Modifier,
    onLineLongPress: ((index: Int, playFromHere: () -> Unit) -> Unit)? = null,
    reduceMotion: Boolean = rememberReduceMotion(),
) {
    // Each song's lyrics fade in fresh (the iPhone app gives each song's lyrics a new identity).
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = {
            fadeIn(tween(LYRICS_FADE_MS, easing = Motion.EaseOut)) togetherWith
                fadeOut(tween(LYRICS_FADE_MS, easing = Motion.EaseOut))
        },
        contentKey = { (it as? LyricsState.Ready)?.lines ?: it::class },
        label = "lyrics",
    ) { shown ->
        when (shown) {
            LyricsState.Loading -> LyricsLoading(Modifier.fillMaxSize())
            LyricsState.Unavailable -> LyricsUnavailable(Modifier.fillMaxSize())
            is LyricsState.Ready -> {
                val prepared = remember(shown.lines) { PreparedLyrics(shown.lines) }
                LyricsList(prepared, positionMs, playing, onSeek, onLineLongPress, reduceMotion, Modifier.fillMaxSize())
            }
        }
    }
}

// The lines, moving the way Better Lyrics (braccato) moves them:
// - The lyrics start moving half a second before a line is due, so it has arrived by the time
//   it's sung. The list jumps to its new place at once, with every row drawn held back where it
//   was; then each row glides into place (Glide). Rows further from the sung one take a little
//   longer, so the lyrics flow rather than move as a block. A move that starts before the last
//   one has finished adds to it, so nothing ever jumps.
// - Lines due within 0.54s of each other move together, and the list aims at the middle of the
//   lines being sung, 37% of the way down.
// - Scrolling pauses the following; it picks up again 3.5s after the scrolling stops, or on
//   "Back to now". Tapping a line plays from it.
// Everything that changes as the song plays is read while drawing or placing layers, so nothing
// recomposes from frame to frame.
@Composable
private fun LyricsList(
    prepared: PreparedLyrics,
    positionMs: () -> Double,
    playing: Boolean,
    onSeek: (Double) -> Unit,
    onLineLongPress: ((Int, () -> Unit) -> Unit)?,
    reduceMotion: Boolean,
    modifier: Modifier,
) {
    val currentPosition by rememberUpdatedState(positionMs)
    val isPlaying = rememberUpdatedState(playing)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val songMs = remember { mutableDoubleStateOf(positionMs()) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val follower = remember(prepared) { LyricsFollower(prepared, songMs, scroll, scope) }
    follower.reduceMotion = reduceMotion
    val haptics = rememberHaptics()
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val style = MaterialTheme.typography.headlineLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        lineBreak = LineBreak.Heading,
    )
    // Where the song is in the lyrics, for the instrumental breaks.
    val moment = remember(prepared) {
        derivedStateOf { LyricMoment.at(songMs.doubleValue + KaraokeLine.LINE_TIMED_LEAD_MS, prepared.lines) }
    }

    // The song's time, every frame while playing or gliding; a few times a second otherwise, to
    // catch a seek while paused without keeping the screen drawing.
    LaunchedEffect(follower) {
        snapshotFlow { isPlaying.value || follower.glides.value.isNotEmpty() }.collectLatest { moving ->
            if (moving) {
                while (true) {
                    withFrameNanos { now ->
                        follower.onFrame(now)
                        songMs.doubleValue = currentPosition()
                    }
                }
            } else {
                while (true) {
                    songMs.doubleValue = currentPosition()
                    delay(PAUSED_POLL_MS)
                }
            }
        }
    }
    // A new group of lines is due: move to it.
    LaunchedEffect(follower) {
        snapshotFlow { prepared.times.group(follower.scrollMs()) }.collect { follower.follow(follower.scrollMs()) }
    }
    // Opening the lyrics starts at the right line, without moving; so does a new size.
    LaunchedEffect(follower) {
        snapshotFlow { follower.frames.version }.collect { follower.place() }
    }
    // Under a finger the following pauses; it picks up again a while after the scrolling stops.
    LaunchedEffect(follower) {
        scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) follower.onUserScroll() }
    }
    LaunchedEffect(follower) {
        snapshotFlow { scroll.isScrollInProgress }.collect { scrolling -> if (!scrolling) follower.onScrollStopped() }
    }

    BoxWithConstraints(modifier) {
        val viewport = if (constraints.hasBoundedHeight) maxHeight else FALLBACK_HEIGHT
        val viewportPx = with(LocalDensity.current) { viewport.toPx() }
        Box(
            Modifier
                .fillMaxWidth()
                .height(viewport)
                // The faded top and bottom edges. Hidden until it's at the right line.
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = if (follower.placed) 1f else 0f
                }
                .drawWithContent {
                    drawContent()
                    drawRect(EdgeFade, blendMode = BlendMode.DstIn)
                },
        ) {
            LyricsColumn(
                follower = follower,
                viewportPx = viewportPx,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = SIDE_MARGIN),
            ) {
                prepared.rows.forEachIndexed { rowIndex, row ->
                    key(rowIndex) {
                        val glide = Modifier.graphicsLayer { translationY = follower.offset(rowIndex) }
                        when (row) {
                            is LyricRow.Line -> {
                                val index = row.index
                                LyricLineRow(
                                    line = prepared.karaoke[index],
                                    text = prepared.lines[index].text,
                                    stopMs = prepared.stops[index],
                                    songMs = songMs,
                                    measurer = measurer,
                                    style = style,
                                    reduceMotion = reduceMotion,
                                    onClick = {
                                        haptics.tap()
                                        follower.jump(index, currentOnSeek)
                                    },
                                    onLongClick = onLineLongPress?.let { menu ->
                                        { menu(index) { follower.jump(index, currentOnSeek) } }
                                    },
                                    modifier = glide,
                                )
                            }
                            is LyricRow.Gap -> BreakDots(row.next, moment, glide)
                        }
                    }
                }
            }
        }
        BackToNow(
            visible = !follower.following,
            reduceMotion = reduceMotion,
            onClick = follower::resume,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.s4),
        )
    }
}

// The rows one under another, with room above and below to bring the first and last lines to the
// anchor. It notes where each row is laid out (not where it's drawn mid-glide) for the follower.
@Composable
private fun LyricsColumn(
    follower: LyricsFollower,
    viewportPx: Float,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = LINE_GAP.roundToPx()
        val top = (viewportPx * ANCHOR).roundToInt()
        val bottom = (viewportPx * (1 - ANCHOR)).roundToInt()
        val rows = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
        val placeables = measurables.map { it.measure(rows) }
        val tops = IntArray(placeables.size)
        var y = top
        placeables.forEachIndexed { i, placeable ->
            if (i > 0) y += gap
            tops[i] = y
            y += placeable.height
        }
        follower.frames.update(tops, placeables.map { it.height }, rowsEnd = y - top, viewport = viewportPx)
        layout(constraints.maxWidth, y + bottom) {
            placeables.forEachIndexed { i, placeable -> placeable.placeRelative(0, tops[i]) }
        }
    }
}

// Where each row is laid out in the scrolling list, in pixels, padding included.
private class RowFrames(count: Int) {
    val top = FloatArray(count)
    val bottom = FloatArray(count)

    // How far the list scrolls: the rows' own length (the padding makes up the screen).
    var length = 0f
        private set
    var viewport = 0f
        private set

    // Goes up whenever any of it changes.
    var version by mutableIntStateOf(0)
        private set

    fun update(tops: IntArray, heights: List<Int>, rowsEnd: Int, viewport: Float) {
        var changed = viewport != this.viewport || rowsEnd.toFloat() != length
        for (i in tops.indices) {
            val rowTop = tops[i].toFloat()
            val rowBottom = (tops[i] + heights[i]).toFloat()
            if (rowTop != top[i] || rowBottom != bottom[i]) changed = true
            top[i] = rowTop
            bottom[i] = rowBottom
        }
        length = rowsEnd.toFloat()
        this.viewport = viewport
        if (changed) version += 1
    }
}

// Where to scroll: the list's top, and the row the lyrics moved to (each row's glide takes longer
// the further it is from it).
private class Target(val top: Float, val row: Int)

// Follows the song through the lyrics: where the list should be, gliding there, and pausing while
// the person scrolls.
@Stable
private class LyricsFollower(
    private val prepared: PreparedLyrics,
    private val songMs: DoubleState,
    private val scroll: ScrollState,
    private val scope: CoroutineScope,
) {
    val frames = RowFrames(prepared.rows.size)
    val glides = mutableStateOf(emptyList<Glide>())
    private val frameNanos = mutableLongStateOf(0L)
    var following by mutableStateOf(true)
        private set

    // The list has been scrolled to the right line for the first time.
    var placed by mutableStateOf(false)
        private set
    var reduceMotion = false
    private var resumeJob: Job? = null
    private var longScroll: Job? = null

    // Where in the song the scrolling looks: ahead of the audio, so lines arrive as they're sung.
    fun scrollMs() = songMs.doubleValue + prepared.leadMs + SCROLL_EARLY_MS

    // How far row [row] is held back from where it's laid out, this frame.
    fun offset(row: Int): Float {
        val list = glides.value
        if (list.isEmpty()) return 0f
        val now = frameNanos.longValue
        var sum = 0f
        for (glide in list) sum += glide.offset(row, now)
        return sum
    }

    // Each frame: new glides start now, finished ones go.
    fun onFrame(nanos: Long) {
        val list = glides.value
        if (list.isNotEmpty()) {
            for (glide in list) if (glide.startNanos == Glide.UNSET) glide.startNanos = nanos
            if (list.all { it.isDone(nanos) }) glides.value = emptyList()
        }
        frameNanos.longValue = nanos
    }

    fun place() {
        if (frames.version == 0) return
        val target = target(scrollMs()) ?: return
        if (!placed) {
            move(target, glide = false)
            placed = true
        } else if (following) {
            move(target, glide = false)
        }
    }

    fun follow(scrollMs: Double) {
        if (!following || !placed) return
        target(scrollMs)?.let { move(it, glide = true) }
    }

    fun resume() {
        resumeJob?.cancel()
        following = true
        scope.launch {
            scroll.stopScroll()
            follow(scrollMs())
        }
    }

    fun jump(line: Int, seek: (Double) -> Unit) {
        val startMs = prepared.lines[line].startMs
        seek(startMs / 1000)
        resumeJob?.cancel()
        following = true
        scope.launch {
            scroll.stopScroll()
            follow(startMs + prepared.leadMs + SCROLL_EARLY_MS)
        }
    }

    fun onUserScroll() {
        following = false
        resumeJob?.cancel()
        // Under a finger, the rows sit in their real places.
        glides.value = emptyList()
    }

    fun onScrollStopped() {
        if (following) return
        resumeJob?.cancel()
        resumeJob = scope.launch {
            delay(RESUME_AFTER_MS)
            resume()
        }
    }

    // The list jumps to [target] at once. Gliding, every row is held back where it was by the same
    // distance and lets go of it over the next second, on top of any glide still going. Further
    // than 1.5 screens (after a seek) it scrolls there instead. With animations turned off on the
    // phone it only jumps, as the handoff asks (and as Compose's own animations do then).
    private fun move(target: Target, glide: Boolean) {
        val delta = target.top - scroll.value
        if (abs(delta) < 0.5f) return
        longScroll?.cancel()
        val animate = glide && !reduceMotion
        if (animate && abs(delta) > frames.viewport * LONGEST_GLIDE) {
            longScroll = scope.launch { scroll.animateScrollTo(target.top.roundToInt(), LongScroll) }
            return
        }
        val moved = scroll.dispatchRawDelta(delta)
        if (animate && moved != 0f) {
            glides.value = glides.value.filterNot { it.isDone(frameNanos.longValue) } + Glide(moved, target.row)
        }
    }

    // Where the list scrolls to (Better Lyrics' computeActiveLinesScrollTop): the middle of the
    // lines being sung at the anchor, keeping the line the singer is on, and the last one due, in
    // view, clear of the faded edges.
    private fun target(scrollMs: Double): Target? {
        val height = frames.viewport
        val times = prepared.times
        val active = times.active(scrollMs)
        val last = active.lastOrNull()
        if (height <= 0 || last == null) return null
        val sung = active.filter { it == last || scrollMs < times.end[it] - ENDING_MS }
        val anchor = times.anchor(sung, scrollMs)

        val top = height * FADED_TOP
        val bottom = height * (1 - FADED_BOTTOM)
        val middle = sung.sumOf { ((frames.top[it] + frames.bottom[it]) / 2).toDouble() } / sung.size
        var y = middle.toFloat() - height * ANCHOR
        y = max(y, frames.bottom[last] - bottom)
        y = min(y, frames.top[last] - top)
        y = min(y, frames.top[sung.first()] - top)
        y = max(y, frames.bottom[anchor] - bottom)
        y = min(y, frames.top[anchor] - top)
        return Target(y.coerceIn(0f, frames.length), last)
    }
}

// An instrumental break: three dots that light up one after another as the break goes by. Shown
// only while it's the break being played.
@Composable
private fun BreakDots(next: Int, moment: State<LyricMoment>, modifier: Modifier) {
    val progress = remember(next, moment) { derivedStateOf { LyricRow.gapProgress(moment.value, next) } }
    val showing by remember(next, moment) { derivedStateOf { LyricRow.current(moment.value) == LyricRow.Gap(next) } }
    val alpha = animateFloatAsState(if (showing) 1f else 0f, tween(BREAK_FADE_MS, easing = CssEaseOut), label = "break")
    Canvas(
        modifier
            .size(BREAK_WIDTH, BREAK_HEIGHT)
            .graphicsLayer { this.alpha = alpha.value }
            .clearAndSetSemantics {},
    ) {
        val dot = BREAK_DOT.toPx()
        val gap = BREAK_DOT_GAP.toPx()
        repeat(3) { i ->
            val lit = (progress.value * 3 - i).coerceIn(0.0, 1.0).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = 0.3f + 0.7f * lit),
                radius = dot / 2 * (0.85f + 0.15f * lit),
                center = Offset(dot / 2 + i * (dot + gap), size.height / 2),
            )
        }
    }
}

// Shown while the following is paused: brings the lyrics back to the line being sung.
@Composable
private fun BackToNow(visible: Boolean, reduceMotion: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val rise = if (reduceMotion) 0 else with(LocalDensity.current) { 6.dp.roundToPx() }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(Motion.rezo(PILL_MS)) + slideInVertically(Motion.rezo(PILL_MS)) { rise },
        exit = fadeOut(Motion.rezo(PILL_MS)) + slideOutVertically(Motion.rezo(PILL_MS)) { rise },
    ) {
        FilledTonalButton(
            onClick = onClick,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Palette.surfaceRaised,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Text(stringResource(R.string.lyrics_back_to_now), style = MaterialTheme.typography.labelLarge)
        }
    }
}

// While the lyrics load: a few lines' worth of placeholder bars where the sung line will be.
@Composable
private fun LyricsLoading(modifier: Modifier) {
    val label = stringResource(R.string.lyrics_loading)
    BoxWithConstraints(modifier.semantics(mergeDescendants = true) { contentDescription = label }) {
        val height = if (constraints.hasBoundedHeight) maxHeight else FALLBACK_HEIGHT
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = (height * ANCHOR - SKELETON_LINE).coerceAtLeast(0.dp))
                .padding(horizontal = SIDE_MARGIN),
            verticalArrangement = Arrangement.spacedBy(SKELETON_GAP),
        ) {
            for (width in SkeletonWidths) Skeleton(Modifier.fillMaxWidth(width).height(SKELETON_LINE))
        }
    }
}

// The song has no lyrics, or they couldn't load.
@Composable
private fun LyricsUnavailable(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        EmptyState(title = stringResource(R.string.lyrics_unavailable), icon = R.drawable.ic_lyrics)
    }
}

// The rows' gap (the iPhone app's 28pt), and the margin either side.
private val LINE_GAP = 28.dp
private val SIDE_MARGIN = Spacing.s8

// The lines being sung sit with their middle this far down the frame.
private const val ANCHOR = 0.37f

// The faded top and bottom edges, which a line being sung stays out of (the handoff: clear to
// opaque by 14%, opaque to clear from 80%).
private const val FADED_TOP = 0.14f
private const val FADED_BOTTOM = 0.2f
private val EdgeFade = Brush.verticalGradient(
    0f to Color.Transparent,
    FADED_TOP to Color.Black,
    1 - FADED_BOTTOM to Color.Black,
    1f to Color.Transparent,
)

// Better Lyrics: the lyrics move this long before a line is due…
private const val SCROLL_EARLY_MS = 500.0

// …and a line this close to its end gives way to the ones coming.
private const val ENDING_MS = 500.0
private const val RESUME_AFTER_MS = 3_500L

// Further than this many screens and the list scrolls there (after a seek) instead of gliding,
// with a smooth 0.6s spring that doesn't bounce.
private const val LONGEST_GLIDE = 1.5f
private val LongScroll = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 110f)
private const val PAUSED_POLL_MS = 100L
private const val LYRICS_FADE_MS = 400
private const val PILL_MS = 240

// When Now Playing doesn't give it a height.
private val FALLBACK_HEIGHT: Dp = 480.dp

private const val BREAK_FADE_MS = 300
private val BREAK_DOT = 12.dp
private val BREAK_DOT_GAP = 10.dp
private val BREAK_WIDTH = BREAK_DOT * 3 + BREAK_DOT_GAP * 2
private val BREAK_HEIGHT = 34.dp

private val SKELETON_LINE = 26.dp
private val SKELETON_GAP = 18.dp
private val SkeletonWidths = listOf(0.86f, 0.58f, 0.74f, 0.46f)

@Preview(heightDp = 600)
@Composable
private fun LyricsContentPreview() {
    PreviewSurface {
        LyricsContent(
            state = LyricsState.Ready(LyricsSamples.lines),
            positionMs = { LyricsSamples.MID_LINE_MS },
            playing = false,
            onSeek = {},
            modifier = Modifier.height(520.dp),
        )
    }
}
