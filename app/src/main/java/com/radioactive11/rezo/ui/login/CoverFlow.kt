package com.radioactive11.rezo.ui.login

import android.graphics.Matrix
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.MotionArtwork
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Where the cover flow is. [index] is the album in the middle, which the screen's backdrop and
 * caption follow.
 */
@Stable
class CoverFlowState(val count: Int, initialIndex: Int = 0) {
    // How far along the ring the covers are, in covers: 2 has the third album in the middle, 2.5
    // is halfway to the fourth (while a finger drags them).
    internal val scroll = Animatable(initialIndex.toFloat())

    val index: Int by derivedStateOf { scroll.value.roundToInt().mod(count) }

    // How far cover k is from the middle right now, the short way round (negative: to the left).
    // Between whole steps while dragging.
    internal fun offsetOf(k: Int): Float {
        val ahead = (k - scroll.value).mod(count.toFloat())
        return if (ahead > count / 2f) ahead - count else ahead
    }

    // Brings cover k to the middle, the short way round (a tap on a side cover, or TalkBack).
    internal suspend fun bringToMiddle(k: Int) {
        val now = scroll.value.roundToInt()
        val ahead = (k - now).mod(count)
        val steps = if (ahead > count / 2) ahead - count else ahead
        scroll.animateTo((now + steps).toFloat(), Motion.rezo(StepMillis))
    }

    // After a swipe: glides to where the flick would carry the covers ([velocity] in covers a
    // second, positive when the finger moves right), to the nearest whole step and at most three
    // away from where the swipe started. [onStep] runs first when that's a different album.
    internal suspend fun settle(start: Int, velocity: Float, onStep: () -> Unit) {
        val carried = scroll.value - velocity * FlickSeconds
        val target = carried.roundToInt().coerceIn(start - MaxFlick, start + MaxFlick)
        if (target != start) onStep()
        // The iPhone app's spring: 0.55s with a little bounce.
        scroll.animateTo(target.toFloat(), spring(dampingRatio = 0.88f, stiffness = 130f), initialVelocity = -velocity)
    }

    private companion object {
        const val StepMillis = 900
        const val FlickSeconds = 0.25f
        const val MaxFlick = 3
    }
}

@Composable
fun rememberCoverFlowState(count: Int, initialIndex: Int = 0): CoverFlowState =
    remember(count) { CoverFlowState(count, initialIndex) }

/**
 * The login screen's 3D cover carousel (handoff 30a): the album in the middle faces you, and two
 * on each side turn towards it. The covers follow your finger as you swipe and glide to the
 * nearest album when you let go (a quick flick goes further); tapping a side cover brings it to the
 * middle. Like the iPhone app, it doesn't move on its own. Purely decorative: it never plays audio.
 *
 * [coverSize] is the design's 204dp, scaled to the screen; every other measurement follows it. The
 * reflections hang below the covers, outside this composable's height.
 */
@Composable
fun CoverFlow(
    records: List<FeaturedRecord>,
    state: CoverFlowState,
    coverSize: Dp,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val coverPx = with(LocalDensity.current) { coverSize.toPx() }
    // The design's measurements are for 204pt covers; this many pixels to its point.
    val unit = coverPx / DesignCover
    // A finger moving this far moves the covers one step: the gap from the middle to the first
    // side cover.
    val stepPx = coverPx * 0.62f
    val corner = RoundedCornerShape(8.dp * (coverSize / DesignCover.dp))

    val current = records[state.index]
    val label = stringResource(R.string.login_featured)
    val value = stringResource(R.string.login_featured_value, current.title, current.artist, state.index + 1, records.size)

    Box(
        modifier
            .fillMaxWidth()
            .height(coverSize)
            .pointerInput(state, stepPx) {
                val tracker = VelocityTracker()
                var start = 0
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        start = state.scroll.value.roundToInt()
                    },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity().x / stepPx
                        scope.launch { state.settle(start, velocity, onStep = haptics::select) }
                    },
                    onDragCancel = { scope.launch { state.settle(start, 0f, onStep = haptics::select) } },
                ) { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch { state.scroll.snapTo(state.scroll.value - dragAmount / stepPx) }
                }
            }
            .pointerInput(state, unit) {
                detectTapGestures { tap ->
                    val fromMiddle = tap.x - size.width / 2f
                    val steps = coverAt(abs(fromMiddle) / unit)
                    if (steps != 0) {
                        haptics.select()
                        val k = state.index + if (fromMiddle < 0) -steps else steps
                        scope.launch { state.bringToMiddle(k.mod(state.count)) }
                    }
                }
            }
            // TalkBack reads it as one control ("Featured albums, Kill Bill by SZA, 4 of 12"):
            // swiping up or down steps through the albums.
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = value
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = state.index.toFloat(),
                    range = 0f..(records.size - 1).toFloat(),
                    steps = (records.size - 2).coerceAtLeast(0),
                )
                setProgress { target ->
                    scope.launch { state.bringToMiddle(target.roundToInt().coerceIn(0, records.size - 1)) }
                    true
                }
            },
    ) {
        records.forEachIndexed { k, record ->
            key(record.id) {
                // Read while drawing, so the covers move without recomposing.
                val position = remember(state) { { state.offsetOf(k) } }
                // Two on each side show; the next ones fade in as they slide into view.
                val shown by remember(state) { derivedStateOf { abs(state.offsetOf(k)) < 3f } }
                // Nearer covers in front, re-sorted every quarter step.
                val depth by remember(state) { derivedStateOf { (abs(state.offsetOf(k)) * 4).roundToInt() } }
                val isCurrent by remember(state) { derivedStateOf { state.index == k } }
                if (shown) {
                    FlowCover(
                        record = record,
                        isCurrent = isCurrent,
                        position = position,
                        coverSize = coverSize,
                        corner = corner,
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(-depth.toFloat()),
                    )
                }
            }
        }
    }
}

// One cover and its reflection, placed (and turned, and dimmed) for how far it is from the middle.
@Composable
private fun FlowCover(
    record: FeaturedRecord,
    isCurrent: Boolean,
    position: () -> Float,
    coverSize: Dp,
    corner: Shape,
    modifier: Modifier = Modifier,
) {
    val placement = remember { FlowPlacement() }
    val scale = coverSize / DesignCover.dp
    val dim = { dimming(abs(position())) }

    Box(
        modifier
            .requiredSize(coverSize)
            // Fades without an offscreen copy, which would cut off the turned sides and reflection.
            .graphicsLayer {
                alpha = (3f - abs(position())).coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithContent {
                val matrix = placement.matrixFor(position(), size.width)
                drawIntoCanvas { canvas ->
                    val saved = canvas.nativeCanvas.save()
                    canvas.nativeCanvas.concat(matrix)
                    drawContent()
                    canvas.nativeCanvas.restoreToCount(saved)
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // The middle cover's shadow (0 30 60 −10 black 70% in the design).
                    val lift = 1f - (abs(position()) * 2f).coerceAtMost(1f)
                    shadowElevation = CentreShadow.toPx() * scale * lift
                    spotShadowColor = Color.Black
                    ambientShadowColor = Color.Black
                    shape = corner
                    clip = true
                }
                .dimmed(dim),
        ) {
            if (isCurrent) {
                LiveCover(record, Modifier.fillMaxSize())
            } else {
                Artwork(
                    url = record.artUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    shape = ArtworkShape.Square,
                    placeholderColor = record.color,
                )
            }
        }
        // Drawn after the cover, so its shadow doesn't darken it (as on the web).
        Reflection(
            record = record,
            coverSize = coverSize,
            corner = corner,
            dim = dim,
            modifier = Modifier.offset(y = coverSize + ReflectionGap * scale),
        )
    }
}

// A flipped copy of the cover just below it, fading from 20% to nothing over its top 38%.
@Composable
private fun Reflection(
    record: FeaturedRecord,
    coverSize: Dp,
    corner: Shape,
    dim: () -> Float,
    modifier: Modifier = Modifier,
) {
    val fade = remember { Brush.verticalGradient(0f to Color.White.copy(alpha = 0.2f), 1f to Color.Transparent) }
    Box(
        modifier
            .requiredSize(coverSize, coverSize * 0.38f)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                clip = true
            }
            .drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = dim())
                drawRect(fade, blendMode = BlendMode.DstIn)
            },
    ) {
        Artwork(
            url = record.artUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(coverSize)
                .graphicsLayer { scaleY = -1f },
            shape = corner,
            placeholderColor = record.color,
        )
    }
}

// The middle cover: its moving cover (silent, looping) when the album has one, over the still. It
// slowly pushes in under a drifting light, as designed. With "Remove animations" on, it's just the
// still cover. Same as the iPhone app's LiveCover.
@Composable
private fun LiveCover(record: FeaturedRecord, modifier: Modifier = Modifier) {
    val still: @Composable (Modifier) -> Unit = { look ->
        MotionArtwork(
            videoUrl = record.motionUrl,
            imageUrl = record.artUrl,
            contentDescription = null,
            modifier = look,
            placeholderColor = record.color,
        )
    }
    if (rememberReduceMotion()) {
        still(modifier)
        return
    }

    val motion = rememberInfiniteTransition(label = "live cover")
    // The design's 14s push (scale 1.03 → 1.12 → 1.07), then the same in reverse, drifting 2–3%.
    val push = motion.animateFloat(1.03f, 1.03f, pushTrack(1.03f, 1.12f, 1.07f, 1.12f), label = "push")
    val driftX = motion.animateFloat(0f, 0f, pushTrack(0f, -0.02f, 0.018f, -0.02f), label = "drift x")
    val driftY = motion.animateFloat(0f, 0f, pushTrack(0f, -0.015f, -0.026f, -0.015f), label = "drift y")
    // A soft light drifting from the bottom-right corner to the top-left and back.
    val light = motion.animateFloat(
        initialValue = 0.6f,
        targetValue = -0.6f,
        animationSpec = infiniteRepeatable(tween(PushMillis, easing = Smooth), RepeatMode.Reverse),
        label = "light",
    )

    Box(
        modifier.drawWithContent {
            drawContent()
            val centre = Offset(size.width * (0.5f + light.value), size.height * (0.5f + light.value))
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                    center = centre,
                    radius = size.width * 0.7f,
                ),
                alpha = LightAlpha,
                blendMode = LightBlend,
            )
        },
    ) {
        still(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = push.value
                    scaleY = push.value
                    translationX = driftX.value * size.width
                    translationY = driftY.value * size.height
                },
        )
    }
}

// Four 7s legs from `start` through three points and back.
private fun pushTrack(start: Float, first: Float, second: Float, third: Float) = infiniteRepeatable(
    keyframes {
        durationMillis = PushMillis * 2
        start at 0 using Smooth
        first at PushMillis / 2 using Smooth
        second at PushMillis using Smooth
        third at PushMillis * 3 / 2 using Smooth
    },
)

// Darkens a cover by how far it is from the middle.
private fun Modifier.dimmed(amount: () -> Float) = drawWithContent {
    drawContent()
    val alpha = amount()
    if (alpha > 0f) drawRect(Color.Black, alpha = alpha)
}

// The design's dimming: none in the middle, 35% one step out, 60% two out.
private fun dimming(distance: Float): Float =
    if (distance <= 1f) distance * 0.35f else min(0.35f + (distance - 1f) * 0.25f, 0.6f)

// Which cover a tap lands on, from how far it is from the middle (in the design's points): the
// middle one, the first side cover (which shows from the middle cover's edge to its own outer
// edge), or the sliver of the second one beyond it.
private fun coverAt(fromMiddle: Float): Int = when {
    fromMiddle <= DesignCover / 2 -> 0
    fromMiddle <= 185f -> 1
    else -> 2
}

// Where a cover sits at `position` steps from the middle (the design's table, and smoothly in
// between while dragging): side covers slide out, sink back 110pt per step and turn 50° to face
// the middle; further ones carry on off screen. Seen from 900pt away, like the design's CSS
// perspective, so further covers shrink and lean exactly as there.
private class FlowPlacement {
    private val matrix = Matrix()
    private val values = FloatArray(9)

    fun matrixFor(position: Float, cover: Float): Matrix {
        val unit = cover / DesignCover
        val distance = abs(position)
        val side = if (position < 0) -1f else 1f
        // How far out, in cover widths: 0.62 for the first step, 0.36 more for the second, then
        // on to 500pt away.
        val out = when {
            distance < 1f -> distance * 0.62f
            distance < 2f -> 0.62f + (distance - 1f) * 0.36f
            distance < 3f -> 0.98f + (distance - 2f) * (Parked - 0.98f)
            else -> Parked
        }
        val x = side * out * cover
        val back = min(distance, 3f) * 110f * unit
        val eye = Eye * unit
        // The CSS's rotateY(angle), then translateZ(-back) and translateX(x), seen from `eye` away.
        // A point (u, v) from the cover's centre lands at
        //   ((u·cos + x) · eye / w,  v · eye / w),  w = eye + back + u·sin,
        // which is one perspective matrix. Positive angles turn the right edge away from you.
        val angle = Math.toRadians(-50.0 * position.coerceIn(-1f, 1f))
        val cos = kotlin.math.cos(angle).toFloat()
        val sin = kotlin.math.sin(angle).toFloat()
        val w = eye + back
        values[Matrix.MSCALE_X] = eye * cos / w
        values[Matrix.MSKEW_X] = 0f
        values[Matrix.MTRANS_X] = eye * x / w
        values[Matrix.MSKEW_Y] = 0f
        values[Matrix.MSCALE_Y] = eye / w
        values[Matrix.MTRANS_Y] = 0f
        values[Matrix.MPERSP_0] = sin / w
        values[Matrix.MPERSP_1] = 0f
        values[Matrix.MPERSP_2] = 1f
        matrix.setValues(values)
        // About the cover's centre.
        val half = cover / 2f
        matrix.preTranslate(-half, -half)
        matrix.postTranslate(half, half)
        return matrix
    }
}

// The design's cover size, in points, which its other measurements are relative to.
private const val DesignCover = 204f

// How far away the viewer is (the design's CSS perspective), in the design's points.
private const val Eye = 900f

// Where covers more than two steps out wait, in cover widths (500pt).
private const val Parked = 500f / DesignCover

private val ReflectionGap = 10.dp
private val CentreShadow = 24.dp

// Half of the push's 14s.
private const val PushMillis = 14_000

// A gentle ease in and out, for the push and the light.
private val Smooth = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

// Soft light needs Android 10. Before that, a fainter plain light.
private val LightBlend = if (Build.VERSION.SDK_INT >= 29) BlendMode.Softlight else BlendMode.SrcOver
private val LightAlpha = if (Build.VERSION.SDK_INT >= 29) 1f else 0.3f
