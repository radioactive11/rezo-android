package com.radioactive11.rezo.ui.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Shader
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.PlaybackStatus
import com.radioactive11.rezo.player.PlayerController
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.QueueState
import com.radioactive11.rezo.ui.components.formatDuration
import com.radioactive11.rezo.ui.theme.Radius
import kotlinx.coroutines.isActive

// Pieces the mini player, Now Playing and the queue share.

// 83.4 → "1:23".
internal fun formatSeconds(seconds: Double): String =
    formatDuration(((if (seconds.isFinite()) seconds else 0.0).coerceAtLeast(0.0) * 1000).toLong())

// The song's length: from the audio once it's loaded, or from the list it came from before that.
internal val PlayerState.lengthSec: Double
    get() = durationSec.takeIf { it > 0 } ?: track?.durationSec ?: 0.0

/**
 * How far into the song it is, for things that move smoothly with the music (a progress bar, the
 * mini player's ring). While [running], it's read from the audio on every frame; otherwise it's
 * updated when the player's position changes (a seek, a new song), so a paused screen draws no
 * frames.
 *
 * Read the returned function while drawing (in a Canvas or graphicsLayer), not while composing, so
 * each frame only redraws.
 */
@Composable
internal fun rememberLivePosition(player: PlayerController, running: Boolean): () -> Double {
    val position = remember(player) { mutableDoubleStateOf(player.currentPositionSec()) }
    LaunchedEffect(player, running) {
        if (running) {
            while (isActive) withFrameNanos { position.doubleValue = player.currentPositionSec() }
        } else {
            player.position.collect { position.doubleValue = player.currentPositionSec() }
        }
    }
    return remember(position) { { position.doubleValue } }
}

// Play, pause, or "try again" after a failure (a spinner shows while loading instead).
@DrawableRes
internal fun playIcon(status: PlaybackStatus): Int = when (status) {
    PlaybackStatus.PLAYING -> R.drawable.ic_pause_filled
    PlaybackStatus.FAILED -> R.drawable.ic_refresh
    else -> R.drawable.ic_play_arrow_filled
}

@Composable
internal fun playLabel(status: PlaybackStatus): String = stringResource(
    when (status) {
        PlaybackStatus.LOADING -> R.string.player_loading
        PlaybackStatus.PLAYING -> R.string.player_pause
        PlaybackStatus.FAILED -> R.string.player_try_again
        PlaybackStatus.IDLE, PlaybackStatus.PAUSED -> R.string.player_play
    },
)

// "Now playing, Kill Bill by SZA, paused, 0:48 of 2:33" (the iPhone app's wording).
@Composable
internal fun nowPlayingDescription(state: PlayerState, track: Track, elapsedSec: Int): String {
    val status = stringResource(
        when (state.status) {
            PlaybackStatus.PLAYING -> R.string.player_state_playing
            PlaybackStatus.LOADING -> R.string.player_state_loading
            PlaybackStatus.FAILED -> R.string.player_state_failed
            PlaybackStatus.IDLE, PlaybackStatus.PAUSED -> R.string.player_state_paused
        },
    )
    val parts = mutableListOf(stringResource(R.string.player_mini_description, track.title, track.artist), status)
    if (state.onPreview) parts += stringResource(R.string.player_state_preview)
    val length = state.lengthSec
    if (length > 0) {
        parts += stringResource(R.string.player_time_of, formatSeconds(elapsedSec.toDouble()), formatSeconds(length))
    }
    return parts.joinToString(", ")
}

// "Playing from": the list, autoplay's songs, or the user's own queue.
@Composable
internal fun playingFrom(queue: QueueState): String = when {
    queue.nowPlaying?.suggested == true -> stringResource(R.string.player_suggestions)
    queue.contextName.isEmpty() -> stringResource(R.string.player_your_queue)
    else -> queue.contextName
}

// What Now Playing's bottom bar offers to play next.
sealed interface UpNext {
    // A song whose place is known: tapping it plays exactly that one.
    data class Song(val item: QueueItem, val place: Place) : UpNext

    // Shuffling the rest of a list: the next one is picked at random when it's time.
    data class Shuffling(val listName: String) : UpNext

    // Nothing after this song (yet: autoplay may be finding more).
    data object Nothing : UpNext

    enum class Place { QUEUED, REMAINING, SUGGESTED }
}

// The order of play (PlayQueue.advance): the user's queue, then the rest of the list (in a random
// order while shuffling), then autoplay's songs.
internal fun QueueState.upNext(): UpNext {
    upNext.firstOrNull()?.let { return UpNext.Song(it, UpNext.Place.QUEUED) }
    if (remaining.isNotEmpty()) {
        return if (shuffle) UpNext.Shuffling(contextName) else UpNext.Song(remaining.first(), UpNext.Place.REMAINING)
    }
    suggested.firstOrNull()?.let { return UpNext.Song(it, UpNext.Place.SUGGESTED) }
    return UpNext.Nothing
}

// "PREVIEW": only Apple's 30-second clip is playing, because the full song couldn't load.
@Composable
internal fun PreviewBadge(modifier: Modifier = Modifier, color: Color = Color.White) {
    val description = stringResource(R.string.player_preview_description)
    Text(
        text = stringResource(R.string.player_preview).uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 0.5.sp),
        color = color,
        maxLines = 1,
        modifier = modifier
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(Radius.art))
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .semantics { contentDescription = description },
    )
}

// The share sheet for a song: its link, with "Title · Artist" as the message.
internal fun shareSong(context: Context, track: Track) {
    val message = context.getString(R.string.player_share_text, track.title, track.artist)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, track.title)
        .putExtra(Intent.EXTRA_TEXT, "$message\n${track.shareUrl}")
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// Where the music plays (the iPhone app's AirPlay button): Android 14 and newer have a system
// picker for speakers, headphones and cast devices. Older phones get Bluetooth settings, the
// closest thing they have.
internal fun showOutputSwitcher(context: Context) {
    if (Build.VERSION.SDK_INT >= 34 && showSystemOutputSwitcher(context)) return
    try {
        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // A phone without Bluetooth settings: nothing to offer.
    }
}

@RequiresApi(34)
private fun showSystemOutputSwitcher(context: Context): Boolean =
    MediaRouter2.getInstance(context).showSystemOutputSwitcher()

/**
 * A cover blurred by [radiusPx] and with its colours deepened by [saturation] (1 = unchanged), for
 * the mini player's tint and Now Playing's cover behind the lyrics. Android 12 and newer only;
 * callers fall back to something simpler on older phones.
 */
@RequiresApi(31)
internal fun blurredArt(radiusPx: Float, saturation: Float): RenderEffect {
    val blur = android.graphics.RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    val colour = ColorMatrix().apply { setSaturation(saturation) }
    val deepen = android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(colour))
    // The blur runs first, then the colour change.
    return android.graphics.RenderEffect.createChainEffect(deepen, blur).asComposeRenderEffect()
}

// Whether this phone can blur (Android 12 and newer).
internal val canBlur: Boolean get() = Build.VERSION.SDK_INT >= 31
