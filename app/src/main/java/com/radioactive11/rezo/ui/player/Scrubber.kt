package com.radioactive11.rezo.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Motion
import kotlin.math.roundToInt

/**
 * How far through the song it is, with the time gone on the left and the time left on the right
 * ("1:19" … "−2:09"). Touch or drag along it to pick a place: the bar thickens while a finger is on
 * it, and the song jumps there when the finger lifts.
 *
 * [position] (seconds) is read while drawing, so the bar can move smoothly on every frame; the
 * times only change once a second. TalkBack reads it as "1:19 of 3:28" and can move it.
 */
@Composable
internal fun Scrubber(
    position: () -> Double,
    lengthSec: Double,
    onSeek: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val seek by rememberUpdatedState(onSeek)
    val length by rememberUpdatedState(lengthSec)
    // 0–1 while a finger is on it.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val thickness by animateDpAsState(if (dragging != null) 11.dp else 6.dp, tween(Motion.BASE, easing = Motion.EaseOut), label = "scrubber")

    val fraction: () -> Float = {
        dragging ?: if (length > 0) (position() / length).toFloat().coerceIn(0f, 1f) else 0f
    }
    // Whole seconds, so the times recompose once a second rather than every frame.
    val shownSec by remember { derivedStateOf { dragging?.let { (it * length).roundToInt() } ?: position().toInt() } }

    val seekLabel = stringResource(R.string.player_seek)
    val state = if (lengthSec > 0) {
        stringResource(R.string.player_time_of, formatSeconds(shownSec.toDouble()), formatSeconds(lengthSec))
    } else {
        formatSeconds(shownSec.toDouble())
    }

    Column(
        modifier.clearAndSetSemantics {
            contentDescription = seekLabel
            stateDescription = state
            if (lengthSec > 0) {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = shownSec.toFloat().coerceIn(0f, lengthSec.toFloat()),
                    range = 0f..lengthSec.toFloat(),
                )
                setProgress { target ->
                    onSeek(target.toDouble())
                    true
                }
            }
        },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (length <= 0) return@awaitEachGesture
                        down.consume()
                        haptics.select()
                        var at = (down.position.x / size.width).coerceIn(0f, 1f)
                        dragging = at
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    seek(at * length)
                                    haptics.tap()
                                    break
                                }
                                at = (change.position.x / size.width).coerceIn(0f, 1f)
                                dragging = at
                                change.consume()
                            }
                        } finally {
                            dragging = null
                        }
                    }
                }
                .drawBehind {
                    val height = thickness.toPx()
                    val top = (size.height - height) / 2
                    val bar = RoundRect(0f, top, size.width, top + height, CornerRadius(height / 2))
                    val fill = if (dragging != null) Color.White else Color.White.copy(alpha = 0.88f)
                    clipPath(Path().apply { addRoundRect(bar) }) {
                        drawRect(Color.White.copy(alpha = 0.22f), Offset(0f, top), Size(size.width, height))
                        drawRect(fill, Offset(0f, top), Size(size.width * fraction(), height))
                    }
                },
        )
        Row(Modifier.fillMaxWidth()) {
            val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            val colour = Color.White.copy(alpha = 0.55f)
            Text(formatSeconds(shownSec.toDouble()), style = style, color = colour)
            Spacer(Modifier.weight(1f))
            Text(
                if (lengthSec > 0) {
                    stringResource(R.string.player_remaining, formatSeconds((lengthSec - shownSec).coerceAtLeast(0.0)))
                } else {
                    stringResource(R.string.player_unknown_time)
                },
                style = style,
                color = colour,
            )
        }
    }
}
