package com.radioactive11.rezo.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.ui.theme.Spacing
import com.radioactive11.rezo.ui.theme.rememberReduceMotion

/**
 * Three bars that bounce like an equalizer while a song plays: the "this is on now" mark on the
 * current song's cover or in place of its track number (the iPhone app's animated `waveform`).
 * While paused, or with animations turned off on the phone, the bars stand still.
 *
 * Give it a size with [modifier] (16–20dp in rows). [contentDescription] is null when the row it
 * sits in already says "Now playing".
 */
@Composable
fun PlayingIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    contentDescription: String? = null,
) {
    val moving = isPlaying && !rememberReduceMotion()
    val heights = if (moving) bouncingHeights() else StillHeights
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(modifier.size(16.dp).then(semantics)) {
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (BARS - 1)) / BARS
        for (i in 0 until BARS) {
            val barHeight = size.height * heights[i].value
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

private const val BARS = 3

// Where the bars rest when nothing moves: a recognisable equalizer shape.
private val StillHeights: List<State<Float>> = listOf(0.55f, 1f, 0.7f).map { height ->
    object : State<Float> {
        override val value = height
    }
}

// Each bar on its own rhythm, so together they never line up.
@Composable
private fun bouncingHeights(): List<State<Float>> {
    val transition = rememberInfiniteTransition(label = "playing")
    val rhythms = remember { listOf(420 to 0.25f, 560 to 0.35f, 480 to 0.2f) }
    return rhythms.mapIndexed { i, (duration, low) ->
        transition.animateFloat(
            initialValue = low,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing), RepeatMode.Reverse),
            label = "bar $i",
        )
    }
}

@Preview
@Composable
private fun PlayingIndicatorPreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s6)) {
            PlayingIndicator(isPlaying = true)
            PlayingIndicator(isPlaying = false)
            PlayingIndicator(isPlaying = true, color = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}
