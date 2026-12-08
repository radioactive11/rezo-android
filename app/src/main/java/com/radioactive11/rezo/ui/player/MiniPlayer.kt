package com.radioactive11.rezo.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.PlaybackStatus
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The mini player (handoff 09_mini_player_31c "Vinyl"), just above the navigation bar on every tab
 * once something has played. The cover is a vinyl disc that turns while the music plays; behind
 * it, the bar is tinted with the cover's colours; then the title over the artist, and previous,
 * play/pause in a progress ring, and next.
 *
 * Tapping it (or swiping it up) calls [onExpand], which slides Now Playing up. Swiping it left or
 * right skips to the next or previous song. Before anything plays it draws nothing, so the
 * navigation bar sits at the bottom on its own.
 *
 * The first time music plays it also asks to show the now-playing notification (Android 13+).
 */
@Composable
fun MiniPlayer(onExpand: () -> Unit, modifier: Modifier = Modifier) {
    val player = AppGraph.player
    val state by player.state.collectAsStateWithLifecycle()
    // Behind Now Playing nobody sees it, so it stops moving.
    val covered = LocalNavigator.current.isNowPlayingOpen
    val menus = LocalItemMenus.current
    val position = rememberLivePosition(player, running = state.isPlaying && !covered)

    AskForNotificationsOnFirstPlay(playing = state.isPlaying)

    // The last song shown stays while the bar slides away (signing out stops the music).
    val held = remember { HeldState() }
    if (state.track != null) held.state = state

    AnimatedVisibility(
        visible = state.track != null,
        // It rises out of the navigation bar, and sinks back into it.
        enter = expandVertically(tween(Motion.SHEET, easing = Motion.EaseOut), expandFrom = Alignment.Bottom) +
            fadeIn(tween(Motion.SHEET, easing = Motion.EaseOut)),
        exit = shrinkVertically(tween(Motion.SHEET, easing = Motion.EaseOut), shrinkTowards = Alignment.Bottom) +
            fadeOut(tween(Motion.BASE, easing = Motion.EaseOut)),
        modifier = modifier,
    ) {
        held.state?.let { shown ->
            MiniPlayerContent(
                state = shown,
                position = position,
                spinning = shown.isPlaying && !covered,
                onExpand = onExpand,
                onToggle = player::toggle,
                onNext = player::next,
                onPrevious = player::previous,
                onLongClick = shown.track?.let { track -> { menus.open(MenuSubject.NowPlaying(track)) } },
            )
        }
    }
}

// Remembers the last state with a song, without being state itself (it only matters while the
// bar animates away).
private class HeldState {
    var state: PlayerState? = null
}

/**
 * Draws the mini player for [state] (which has a song). [position] gives the seconds into the song
 * and is read while drawing, so the ring moves on every frame without recomposing. The disc turns
 * while [spinning]. [onLongClick] opens the song's menu (handoff 11).
 */
@Composable
fun MiniPlayerContent(
    state: PlayerState,
    position: () -> Double,
    spinning: Boolean,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val track = state.track ?: return
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val angle = rememberDiscAngle(track.id, spinning && !reduceMotion)

    // How far the content follows a sideways swipe, springing back when let go.
    val swipe = remember { Animatable(0f) }
    val latestNext by rememberUpdatedState(onNext)
    val latestPrevious by rememberUpdatedState(onPrevious)
    val latestExpand by rememberUpdatedState(onExpand)

    val length = state.lengthSec
    val elapsed by remember(length) { derivedStateOf { position().toInt() } }
    val description = nowPlayingDescription(state, track, elapsed)
    val actions = listOf(
        CustomAccessibilityAction(playLabel(state.status)) { onToggle(); true },
        CustomAccessibilityAction(stringResource(R.string.player_next)) { onNext(); true },
        CustomAccessibilityAction(stringResource(R.string.player_previous)) { onPrevious(); true },
    )
    val openLabel = stringResource(R.string.player_open)

    // The navigation bar's colour around it, so the mini player and the bar read as one panel.
    Box(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(Radius.xl),
            color = Palette.gray800,
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth().height(64.dp),
        ) {
            Box(
                Modifier
                    .semantics(mergeDescendants = true) {
                        contentDescription = description
                        customActions = actions
                    }
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onLongClick = onLongClick,
                        onClick = {
                            haptics.tap()
                            onExpand()
                        },
                    )
                    .pointerInput(Unit) {
                        val skipAt = with(density) { 56.dp.toPx() }
                        val openAt = with(density) { 24.dp.toPx() }
                        var total = Offset.Zero
                        detectDragGestures(
                            onDragStart = { total = Offset.Zero },
                            onDragCancel = { scope.launch { swipe.animateTo(0f, Motion.rezo(Motion.BASE)) } },
                            onDragEnd = {
                                val sideways = abs(total.x) > abs(total.y)
                                when {
                                    sideways && total.x <= -skipAt -> { haptics.tap(); latestNext() }
                                    sideways && total.x >= skipAt -> { haptics.tap(); latestPrevious() }
                                    !sideways && total.y <= -openAt -> { haptics.tap(); latestExpand() }
                                }
                                scope.launch { swipe.animateTo(0f, Motion.rezo(Motion.SLOW)) }
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                total += amount
                                if (abs(total.x) > abs(total.y)) scope.launch { swipe.snapTo(total.x * 0.35f) }
                            },
                        )
                    },
            ) {
                CoverTint(track, Modifier.matchParentSize())
                Row(
                    Modifier.fillMaxSize().padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Disc(track, angle, reduceMotion, size = 48.dp)
                    TitleAndArtist(
                        state = state,
                        track = track,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                translationX = swipe.value
                                alpha = 1f - (abs(swipe.value) / (size.width.coerceAtLeast(1f) * 0.6f)).coerceIn(0f, 0.6f)
                            },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { haptics.tap(); onPrevious() }) {
                            Icon(
                                painterResource(R.drawable.ic_skip_previous_filled),
                                contentDescription = stringResource(R.string.player_previous),
                                tint = Color.White,
                            )
                        }
                        ProgressRing(
                            status = state.status,
                            progress = { if (length > 0) (position() / length).toFloat().coerceIn(0f, 1f) else 0f },
                            onClick = { haptics.tap(); onToggle() },
                        )
                        IconButton(onClick = { haptics.tap(); onNext() }) {
                            Icon(
                                painterResource(R.drawable.ic_skip_next_filled),
                                contentDescription = stringResource(R.string.player_next),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

// The title over the artist (or, when the song can't play, why). A new song's text rises in.
@Composable
private fun TitleAndArtist(state: PlayerState, track: Track, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = state,
        contentKey = { it.track?.id },
        transitionSpec = {
            (fadeIn(tween(380, easing = Motion.EaseOut)) + slideInVertically(tween(380, easing = Motion.EaseOut)) { it / 10 })
                .togetherWith(fadeOut(tween(Motion.FAST)))
        },
        // The bar already reads all of this out as one sentence.
        modifier = modifier.clearAndSetSemantics {},
        label = "mini player song",
    ) { shown ->
        val song = shown.track ?: track
        // With very large text there's only room for the title (the bar keeps its height).
        val titleOnly = LocalDensity.current.fontScale > 1.3f
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (shown.onPreview) PreviewBadge()
            }
            val error = shown.error
            if (!titleOnly) {
                Text(
                    text = error ?: song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) Palette.danger else Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// The bar's tint: the cover, blurred and deepened to fill it, under a dark wash that keeps the white
// text readable over light covers. Phones before Android 12 can't blur, so they get a tiny copy of
// the cover stretched to fill (soft on its own) under a darker wash.
@Composable
private fun CoverTint(track: Track, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Box(modifier.clip(RectangleShape)) {
        Artwork(
            url = track.image,
            contentDescription = null,
            shape = RectangleShape,
            pixels = if (canBlur) 100 else 50,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    // Overfilled, so the blur's soft edges fall outside the bar.
                    scaleX = 1.4f
                    scaleY = 1.4f
                    if (canBlur) renderEffect = blurredArt(with(density) { 14.dp.toPx() }, saturation = 1.9f)
                },
        )
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (canBlur) 0.38f else 0.5f)))
    }
}

/**
 * The cover as a vinyl record: fine grooves over it and a dark spindle hole in the middle (which
 * doesn't turn). It turns by [angle] degrees. With animations off on the phone, it's a plain round
 * cover.
 */
@Composable
private fun Disc(track: Track, angle: () -> Float, reduceMotion: Boolean, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { rotationZ = angle() }) {
            Artwork(track.image, contentDescription = null, shape = ArtworkShape.Circle, modifier = Modifier.matchParentSize())
            if (!reduceMotion) Grooves(Modifier.matchParentSize())
        }
        if (!reduceMotion) Spindle(Modifier.size(size * 0.22f))
    }
}

// A record's grooves: a fine dark ring every 3dp, darkening the cover beneath.
@Composable
private fun Grooves(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val step = 3.dp.toPx()
        val line = Stroke(width = 0.5.dp.toPx())
        var radius = 2.75.dp.toPx()
        while (radius < size.minDimension / 2) {
            drawCircle(Color.Black.copy(alpha = 0.14f), radius = radius, style = line, blendMode = BlendMode.Multiply)
            radius += step
        }
    }
}

// The hole in the middle: near-black with a faint light ring.
@Composable
private fun Spindle(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawCircle(Color.White.copy(alpha = 0.35f))
        drawCircle(Palette.gray950, radius = size.minDimension / 2 - 1.5.dp.toPx())
    }
}

// Play/pause inside a thin white ring that fills clockwise from 12 o'clock as the song plays. A
// spinning ring while the song loads.
@Composable
private fun ProgressRing(status: PlaybackStatus, progress: () -> Float, onClick: () -> Unit) {
    val track = Color.White.copy(alpha = 0.3f)
    val label = playLabel(status)
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (status == PlaybackStatus.LOADING) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize().padding(3.dp),
                color = Color.White,
                strokeWidth = 2.5.dp,
                trackColor = track,
                strokeCap = StrokeCap.Round,
            )
        } else {
            CircularProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxSize().padding(3.dp),
                color = Color.White,
                strokeWidth = 2.5.dp,
                trackColor = track,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
            )
            Icon(
                painterResource(playIcon(status)),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * How far the disc has turned, in degrees: a full turn every 7 seconds while [spinning]. Pausing
 * freezes it where it is and playing carries on from there; a new song ([trackId]) starts it from 0.
 */
@Composable
private fun rememberDiscAngle(trackId: String, spinning: Boolean): () -> Float {
    val spin = remember { DiscSpin() }
    LaunchedEffect(trackId) { spin.angle = 0f }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = -1L
        while (isActive) {
            withFrameNanos { now ->
                if (last >= 0) spin.angle = (spin.angle + (now - last) / 1e9f * DEGREES_PER_SECOND) % 360f
                last = now
            }
        }
    }
    return remember(spin) { { spin.angle } }
}

@Stable
private class DiscSpin {
    var angle by mutableFloatStateOf(0f)
}

private const val DEGREES_PER_SECOND = 360f / 7f

@Preview
@Composable
private fun MiniPlayerPreview() {
    PreviewSurface {
        MiniPlayerContent(PlayerSamples.playing, { 48.0 }, spinning = false, onExpand = {}, onToggle = {}, onNext = {}, onPrevious = {})
        MiniPlayerContent(PlayerSamples.loading, { 0.0 }, spinning = false, onExpand = {}, onToggle = {}, onNext = {}, onPrevious = {})
        MiniPlayerContent(PlayerSamples.failed, { 0.0 }, spinning = false, onExpand = {}, onToggle = {}, onNext = {}, onPrevious = {})
    }
}
