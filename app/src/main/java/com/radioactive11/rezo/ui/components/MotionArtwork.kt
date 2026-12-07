package com.radioactive11.rezo.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.os.PowerManager
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing
import com.radioactive11.rezo.ui.theme.rememberReduceMotion
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A cover that can move (the iPhone app's MotionArtwork): a short, silent, looping video (an
 * album's moving cover, an artist's editorial video) over its still image. The still shows until
 * the video's first frame is ready, then the video fades in over it, so a slow or failed load just
 * leaves the still. Both fill whatever size they're given, cropping the edges.
 *
 * - [videoUrl]: the HLS (or MP4) link; null shows only the still.
 * - [tallVideoUrl]: an album's tall (3:4) moving cover, when it has one. With both, it plays the
 *   one that loses less to cropping in the space it's given: the tall one in a space clearly taller
 *   than wide (Now Playing on a long phone), the square one otherwise.
 * - [imageUrl]: the still, as for [Artwork] (sized automatically, or at [imagePixels]).
 * - [playing]: false pauses the video, for callers that know better than the screen: Now Playing
 *   following the music, a page whose header has scrolled away.
 *
 * The video has its own little player, separate from the music: it never makes a sound, never asks
 * for audio focus and never shows in the notification, so the music carries on. It also pauses by
 * itself while it's off the screen or the app is in the background, and lets go of the player
 * when it leaves the screen for good. The still is all you get when the phone's "Remove
 * animations" setting is on, in Battery Saver, with Data Saver on a metered network, and in
 * previews and screenshot tests.
 */
@Composable
fun MotionArtwork(
    videoUrl: String?,
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tallVideoUrl: String? = null,
    playing: Boolean = true,
    shape: Shape = ArtworkShape.Square,
    imagePixels: Int? = null,
    @DrawableRes fallbackIcon: Int? = null,
    placeholderColor: Color = Palette.artworkPlaceholder,
) {
    val reduceMotion = rememberReduceMotion()
    val motionAllowed = rememberMotionAllowed()
    val moves = !LocalInspectionMode.current && !reduceMotion && motionAllowed
    BoxWithConstraints(modifier.clip(shape)) {
        Artwork(
            url = imageUrl,
            contentDescription = contentDescription,
            modifier = Modifier.matchParentSize(),
            shape = ArtworkShape.Square,
            pixels = imagePixels,
            fallbackIcon = fallbackIcon,
            placeholderColor = placeholderColor,
        )
        val shapeOfSpace = if (constraints.hasBoundedWidth && constraints.hasBoundedHeight && maxHeight > 0.dp) {
            maxWidth / maxHeight
        } else {
            1f
        }
        val url = pickVideo(square = videoUrl, tall = tallVideoUrl, shapeOfSpace = shapeOfSpace)
        if (url != null && moves) {
            // A new link starts a new player.
            key(url) {
                LoopingVideo(url = url, playing = playing, modifier = Modifier.matchParentSize())
            }
        }
    }
}

// Of an album's two moving covers, the one that keeps more of itself when cropped to fill a space
// of [shapeOfSpace] (width over height). In a space between square and 3:4, the square video loses
// its sides and the tall one its top and bottom. They lose the same amount at a width of √(3/4) of
// the height (about 7:6 tall), so the tall one is picked for anything taller than that.
private fun pickVideo(square: String?, tall: String?, shapeOfSpace: Float): String? = when {
    square == null -> tall
    tall == null -> square
    shapeOfSpace < TALL_SWITCH -> tall
    else -> square
}

private val TALL_SWITCH = sqrt(3f / 4f)

// The video itself: a TextureView (unlike a SurfaceView it clips, fades and moves with the
// composables around it) showing a muted ExoPlayer, cropped to fill like the still.
@OptIn(UnstableApi::class)
@Composable
private fun LoopingVideo(url: String, playing: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    // Made once the cover is really on screen (not while a composition is only being tried out),
    // and let go of when it leaves.
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var firstFrame by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // Width over height, once the video says (0 until then).
    var aspect by remember { mutableFloatStateOf(0f) }
    // Goes up each time a decoder breaks and the video starts again with another one.
    var attempt by remember { mutableIntStateOf(0) }

    DisposableEffect(url, attempt) {
        val created = MotionPlayer.create(context, url)
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrame = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            // When the phone's video decoder breaks partway (the emulator's own H.264 decoder does
            // with Apple's videos), it's left out and the video starts again with the next one,
            // usually Android's software decoder. Anything else, or a decoder breaking again,
            // leaves the still. It isn't tried again until the cover is shown afresh.
            override fun onPlayerError(error: PlaybackException) {
                val decoder = ((error as? ExoPlaybackException)?.cause as? MediaCodecDecoderException)?.codecInfo?.name
                if (decoder != null && attempt < MAX_DECODER_RETRIES) {
                    MotionPlayer.leaveOut(decoder)
                    firstFrame = false
                    attempt++
                } else {
                    failed = true
                }
            }
        }
        created.addListener(listener)
        player = created
        onDispose {
            player = null
            created.removeListener(listener)
            created.release()
        }
    }

    // Only while it can be seen: on screen, and the app in front.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var onScreen by remember { mutableStateOf(true) }
    val shouldPlay = playing && onScreen && lifecycle.isAtLeast(Lifecycle.State.STARTED) && !failed
    LaunchedEffect(player, shouldPlay) {
        player?.playWhenReady = shouldPlay
    }

    val current = player
    if (failed || current == null) return
    val alpha by animateFloatAsState(
        targetValue = if (firstFrame) 1f else 0f,
        animationSpec = tween(VIDEO_FADE_MILLIS),
        label = "video fade",
    )
    Box(
        modifier
            .clipToBounds()
            .onVisibilityChanged(minFractionVisible = 0.01f) { visible -> onScreen = visible },
    ) {
        // A new view for each player: the view is only handed to the player it was made with, so
        // a player made again (after a decoder broke) needs its own.
        key(current) {
            AndroidView(
                factory = { viewContext -> TextureView(viewContext).also(current::setVideoTextureView) },
                onRelease = current::clearVideoTextureView,
                modifier = Modifier
                    .cropToFill(aspect)
                    .graphicsLayer { this.alpha = alpha },
            )
        }
    }
}

// Sizes the video to cover the space it's given at its own shape, centred, so the edges that
// don't fit are cut off (the still's ContentScale.Crop). Until its shape is known, it fills.
private fun Modifier.cropToFill(aspect: Float): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    if (aspect <= 0f || !constraints.hasBoundedWidth || !constraints.hasBoundedHeight || height == 0) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val (videoWidth, videoHeight) = if (width.toFloat() / height > aspect) {
        width to (width / aspect).roundToInt()
    } else {
        (height * aspect).roundToInt() to height
    }
    val placeable = measurable.measure(Constraints.fixed(videoWidth, videoHeight))
    layout(width, height) { placeable.place((width - videoWidth) / 2, (height - videoHeight) / 2) }
}

// Moving covers are extra, so they stay still when the phone is saving battery or mobile data
// (the handoff's Low Power Mode and Low Data Mode). Checked when the cover appears.
@Composable
private fun rememberMotionAllowed(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val power = context.getSystemService(PowerManager::class.java)
        val network = context.getSystemService(ConnectivityManager::class.java)
        val savingBattery = power?.isPowerSaveMode == true
        // Reading the network needs ACCESS_NETWORK_STATE (which Media3 brings); without it, assume not.
        val savingData = try {
            network != null && network.isActiveNetworkMetered &&
                network.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        } catch (_: SecurityException) {
            false
        }
        !savingBattery && !savingData
    }
}

private const val VIDEO_FADE_MILLIS = 600

// How many broken decoders a cover gets past before settling for the still.
private const val MAX_DECODER_RETRIES = 2

@OptIn(UnstableApi::class)
private object MotionPlayer {
    // Decoders that broke while playing a moving cover, by name. Covers made afterwards (for the
    // rest of the session) skip them and use the next decoder Android offers.
    private val brokenDecoders: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun leaveOut(decoder: String) {
        brokenDecoders += decoder
    }

    private val workingDecoders = MediaCodecSelector { mimeType, secure, tunneling ->
        MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling).filter { it.name !in brokenDecoders }
    }

    // Moving covers loop for as long as a page is open, and come back on every visit, so their
    // pieces are kept on the phone (up to 64 MB, oldest dropped first) rather than downloaded again
    // on every loop. One cache for the whole app, as the cache can only be opened once.
    @Volatile
    private var cache: SimpleCache? = null

    private fun cache(context: Context): SimpleCache = cache ?: synchronized(this) {
        cache ?: SimpleCache(
            File(context.cacheDir, "motion-covers"),
            LeastRecentlyUsedCacheEvictor(64L * 1024 * 1024),
            StandaloneDatabaseProvider(context),
        ).also { cache = it }
    }

    fun create(context: Context, url: String): ExoPlayer {
        val app = context.applicationContext
        // Pictures only: with no audio renderer there's no sound to play, so nothing here can
        // interrupt the music or ask Android for audio focus.
        val videoOnly = RenderersFactory { handler, videoListener, _, _, _ ->
            arrayOf(
                MediaCodecVideoRenderer.Builder(app)
                    .setMediaCodecSelector(workingDecoders)
                    .setEnableDecoderFallback(true)
                    .setEventHandler(handler)
                    .setEventListener(videoListener)
                    .build(),
            )
        }
        val source = CacheDataSource.Factory()
            .setCache(cache(app))
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(app))
        // A few seconds ahead is plenty for a short loop, and keeps the download small.
        val buffering = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_000, 8_000, 1_000, 2_000)
            .build()
        return ExoPlayer.Builder(app, videoOnly, DefaultMediaSourceFactory(source))
            .setLoadControl(buffering)
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_NONE)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(url))
                // Ready the first frame straight away, paused until it's wanted.
                playWhenReady = false
                prepare()
            }
    }
}

@Preview
@Composable
private fun MotionArtworkPreview() {
    PreviewSurface {
        MotionArtwork(
            videoUrl = "https://example.com/motion.m3u8",
            imageUrl = "https://example.com/cover.jpg",
            contentDescription = null,
            modifier = Modifier.size(200.dp),
            shape = ArtworkShape.rounded(Spacing.s5),
        )
        MotionArtwork(
            videoUrl = null,
            imageUrl = null,
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            fallbackIcon = R.drawable.ic_album,
        )
    }
}
