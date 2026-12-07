package com.radioactive11.rezo.ui.player

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.catalog.Catalog
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.LyricsState
import com.radioactive11.rezo.player.PlaybackStatus
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.player.QueueState
import com.radioactive11.rezo.player.RepeatMode
import com.radioactive11.rezo.player.SleepTimer
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.MotionArtwork
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.player.lyrics.LyricsView
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.RezoTheme
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Now Playing, full screen over the whole app, navigation bar included (handoff 02_now_playing_19b
 * "Full bleed"): the cover across the top, melting into the background, the title and artist over
 * its bottom, then the scrubber, the controls, a row of actions and the next song. Turning lyrics on
 * blurs the cover and shows them over it. Up next opens the queue.
 *
 * The app frame always composes it and says whether it's up with [expanded]; it slides itself up
 * and down. It closes with [onCollapse]: the chevron, a swipe down (anywhere but the lyrics, which
 * scroll), or Android's back, whose predictive gesture shrinks it as the finger moves. Opening a
 * page from it (an artist, an album) goes through LocalNavigator, which also closes it.
 */
@Composable
fun NowPlayingOverlay(expanded: Boolean, onCollapse: () -> Unit) {
    // How far it's been dragged down, and how far along Android's back gesture is (0–1).
    var dragY by remember { mutableFloatStateOf(0f) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backFromRight by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(expanded) {
        if (expanded) {
            dragY = 0f
            backProgress = 0f
        }
    }

    PredictiveBackHandler(enabled = expanded) { gesture ->
        try {
            gesture.collect { event ->
                backProgress = event.progress
                backFromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
            }
            onCollapse()
        } catch (cancelled: CancellationException) {
            // The finger went back: grow to full size again. (This coroutine is ending, so the
            // animation runs in another.)
            scope.launch {
                animate(backProgress, 0f, animationSpec = Motion.rezo(Motion.BASE)) { value, _ -> backProgress = value }
            }
            throw cancelled
        }
    }

    AnimatedVisibility(
        visible = expanded,
        enter = slideInVertically(tween(Motion.SHEET, easing = Motion.EaseOut)) { it },
        exit = slideOutVertically(tween(Motion.SHEET, easing = Motion.EaseOut)) { it },
    ) {
        val density = LocalDensity.current
        val haptics = rememberHaptics()
        val closeAt = with(density) { CLOSE_DISTANCE.toPx() }
        val flingAt = with(density) { CLOSE_FLING.toPx() }
        val drag = rememberDraggableState { delta ->
            val next = (dragY + delta).coerceAtLeast(0f)
            // A bump as it passes the point where letting go closes it.
            if ((dragY > closeAt) != (next > closeAt)) haptics.thud()
            dragY = next
        }
        NowPlayingScreen(
            onClose = onCollapse,
            modifier = Modifier
                .draggable(
                    state = drag,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (dragY > closeAt || velocity > flingAt) {
                            onCollapse()
                        } else {
                            animate(dragY, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f)) { value, _ -> dragY = value }
                        }
                    },
                )
                .graphicsLayer {
                    // Material's predictive back for a full-screen layer: it shrinks a little and
                    // moves towards the side the gesture comes from, with rounded corners.
                    val back = backProgress
                    val scale = 1f - 0.1f * back
                    scaleX = scale
                    scaleY = scale
                    translationX = (if (backFromRight) -1f else 1f) * 8.dp.toPx() * back
                    translationY = dragY
                    val corners = maxOf(back, (dragY / closeAt).coerceIn(0f, 1f))
                    if (corners > 0f) {
                        shape = RoundedCornerShape(28.dp * corners)
                        clip = true
                    }
                },
        )
    }
}

// Dragged this far down, letting go closes it; a flick this fast (per second) does too.
private val CLOSE_DISTANCE = 140.dp
private val CLOSE_FLING = 1_200.dp

// Now Playing for whatever the player has: reads the engine and hands plain state to the content.
@Composable
private fun NowPlayingScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val player = AppGraph.player
    val likes = AppGraph.likes
    val state by player.state.collectAsStateWithLifecycle()
    val queue by player.queue.collectAsStateWithLifecycle()
    val liked by likes.liked.collectAsStateWithLifecycle()
    val lyrics by player.currentLyrics.collectAsStateWithLifecycle(LyricsState.Loading)
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val position = rememberLivePosition(player, running = state.isPlaying)

    var lyricsOn by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    // The mini player's (or a menu's) Lyrics opens straight onto them.
    LaunchedEffect(navigator.lyricsRequested) {
        if (navigator.consumeLyricsRequest()) lyricsOn = true
    }
    val track = state.track
    LaunchedEffect(track?.id) { track?.let { likes.want(it.id) } }
    // The album's moving covers, looked up as each song comes on (Catalog keeps them for the
    // session, so going back to an album is instant).
    val albumId = track?.albumId
    val motion by produceState<Catalog.MotionCovers?>(null, albumId) {
        value = albumId?.let { AppGraph.catalog.motionCovers(it) }
    }

    val noLyrics = stringResource(R.string.player_no_lyrics)
    val likedText = stringResource(R.string.player_liked)
    val unlikedText = stringResource(R.string.player_unliked)
    val hasLyrics = lyrics !is LyricsState.Unavailable

    NowPlayingContent(
        state = state,
        queue = queue,
        position = position,
        liked = track != null && track.id in liked,
        hasLyrics = hasLyrics,
        lyricsOn = lyricsOn,
        queueOpen = showQueue,
        motion = motion,
        modifier = modifier,
        actions = NowPlayingActions(
            onClose = onClose,
            onToggle = player::toggle,
            onNext = player::next,
            onPrevious = player::previous,
            onSeek = player::seek,
            onToggleShuffle = player::toggleShuffle,
            onCycleRepeat = player::cycleRepeat,
            onToggleLike = toggleLike@{
                val song = track ?: return@toggleLike
                val wasLiked = song.id in liked
                scope.launch {
                    if (likes.set(song, !wasLiked)) toaster.show(if (wasLiked) unlikedText else likedText)
                }
            },
            onToggleLyrics = { if (hasLyrics) lyricsOn = !lyricsOn else toaster.show(noLyrics) },
            onOutput = { showOutputSwitcher(context) },
            onShare = { track?.let { shareSong(context, it) } },
            onOpenQueue = { showQueue = true },
            onPlayUpNext = { next ->
                when (next) {
                    is UpNext.Song -> when (next.place) {
                        UpNext.Place.QUEUED -> player.jumpToQueued(next.item.id)
                        UpNext.Place.REMAINING -> player.jumpToRemaining(next.item.id)
                        UpNext.Place.SUGGESTED -> player.jumpToSuggested(next.item.id)
                    }
                    is UpNext.Shuffling -> player.next()
                    UpNext.Nothing -> showQueue = true
                }
            },
            onOpenArtist = { song -> song.artistId?.let { navigator.open(Route.Artist(it, song.artist)) } },
            onOpenAlbum = { song -> song.albumId?.let { navigator.open(Route.Album(it, song.album)) } },
            onSleepTimer = player::setSleepTimer,
        ),
    )

    if (showQueue) QueueSheet(onDismiss = { showQueue = false })
}

/** Everything Now Playing can do, as plain callbacks (previews and tests leave them empty). */
class NowPlayingActions(
    val onClose: () -> Unit = {},
    val onToggle: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onSeek: (Double) -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onToggleLike: () -> Unit = {},
    val onToggleLyrics: () -> Unit = {},
    val onOutput: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onOpenQueue: () -> Unit = {},
    val onPlayUpNext: (UpNext) -> Unit = {},
    val onOpenArtist: (Track) -> Unit = {},
    val onOpenAlbum: (Track) -> Unit = {},
    val onSleepTimer: (SleepTimer?) -> Unit = {},
)

/**
 * Draws Now Playing for [state] and [queue]. [position] gives the seconds into the song and is
 * read while drawing. [hasLyrics] is false when the song has none (the Lyrics button dims);
 * [lyricsOn] shows them over the blurred cover. [motion]: the album's moving covers, when it has
 * them; they play over the still cover while the music plays.
 */
@Composable
fun NowPlayingContent(
    state: PlayerState,
    queue: QueueState,
    position: () -> Double,
    liked: Boolean,
    hasLyrics: Boolean,
    lyricsOn: Boolean,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
    queueOpen: Boolean = false,
    motion: Catalog.MotionCovers? = null,
) {
    val track = state.track
    BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
        if (track == null) {
            // Nothing to show (the music was stopped): just a way out.
            Header(source = null, track = null, sleepTimer = null, actions = actions, modifier = Modifier.statusBarsPadding())
            return@BoxWithConstraints
        }
        val showLyrics = lyricsOn && hasLyrics
        // A phone on its side is too short for the cover to take what the controls leave, so the
        // cover gets a fixed height and the screen scrolls.
        val short = maxHeight < 600.dp
        Column(
            if (short) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Cover(
                state = state,
                track = track,
                source = playingFrom(queue),
                liked = liked,
                showLyrics = showLyrics,
                motion = motion,
                actions = actions,
                modifier = if (short) {
                    Modifier.fillMaxWidth().height(320.dp)
                } else {
                    Modifier.fillMaxWidth().weight(1f).heightIn(min = 240.dp)
                },
            )
            // On wide screens the controls keep a phone's width.
            Controls(
                state = state,
                queue = queue,
                position = position,
                hasLyrics = hasLyrics,
                lyricsOn = showLyrics,
                queueOpen = queueOpen,
                actions = actions,
                modifier = Modifier.widthIn(max = MAX_CONTROLS_WIDTH).padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(20.dp))
            UpNextBar(
                next = queue.upNext(),
                findingMore = state.findingMore,
                onPlay = actions.onPlayUpNext,
                onOpenQueue = actions.onOpenQueue,
                modifier = Modifier.widthIn(max = MAX_CONTROLS_WIDTH).padding(horizontal = 16.dp),
            )
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

// The screen's background, which the cover melts into (the handoff's #0B0B0C).
private val Background = Palette.gray950

private val MAX_CONTROLS_WIDTH = 560.dp

// The cover, edge to edge, with the top bar over it and the title over its bottom. When the album
// has a moving cover, it plays over the still one in time with the music: the tall version when
// the space is clearly taller than wide (a long phone), the square one otherwise. With lyrics on
// it blurs, darkens and grows a little, and the lyrics fade in over it.
@Composable
private fun Cover(
    state: PlayerState,
    track: Track,
    source: String,
    liked: Boolean,
    showLyrics: Boolean,
    motion: Catalog.MotionCovers?,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val blur by animateFloatAsState(if (showLyrics) 1f else 0f, tween(550, easing = Motion.EaseOut), label = "lyrics blur")
    Box(modifier.clipToBounds()) {
        AnimatedContent(
            targetState = track,
            contentKey = { it.id },
            transitionSpec = { fadeIn(tween(420, easing = Motion.EaseOut)) togetherWith fadeOut(tween(420)) },
            modifier = Modifier.matchParentSize(),
            label = "cover",
        ) { shown ->
            // Only this song's album's covers: right after a change they can still be the last
            // album's for a moment.
            val covers = motion?.takeIf { it.albumId == shown.albumId }
            MotionArtwork(
                videoUrl = covers?.square,
                tallVideoUrl = covers?.tall,
                imageUrl = shown.image,
                contentDescription = null,
                playing = state.isPlaying,
                shape = ArtworkShape.Square,
                imagePixels = 1200,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f + 0.15f * blur
                        scaleX = scale
                        scaleY = scale
                        if (canBlur && blur > 0.01f) {
                            renderEffect = blurredArt(with(density) { 30.dp.toPx() } * blur, saturation = 1f + 0.4f * blur)
                        }
                    },
            )
        }
        // Darker behind the lyrics (to 45%), so they stay readable. Phones that can't blur get a
        // darker veil instead, since the sharp cover shows through.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = blur }
                .background(Color.Black.copy(alpha = if (canBlur) 0.55f else 0.78f)),
        )
        // Darker at the very top, behind the status bar, then melting into the background below.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f),
                    0.24f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Background,
                ),
            ),
        )

        AnimatedVisibility(
            visible = showLyrics,
            enter = fadeIn(tween(400, easing = Motion.EaseOut)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.matchParentSize(),
        ) {
            LyricsView(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    // Full width: LyricsView keeps its own side margins.
                    .padding(top = 68.dp, bottom = 104.dp),
            )
        }

        Header(
            source = source,
            track = track,
            sleepTimer = state.sleepTimer,
            actions = actions,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
        )
        TitleRow(
            state = state,
            liked = liked,
            actions = actions,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 12.dp, bottom = 16.dp),
        )
    }
}

// A handle that hints at swiping down, then Close, where the music is playing from, and the menu.
@Composable
private fun Header(
    source: String?,
    track: Track?,
    sleepTimer: SleepTimer?,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(width = 32.dp, height = 4.dp)
                .background(Color.White.copy(alpha = 0.35f), CircleShape),
        )
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIconButton(
                icon = R.drawable.ic_keyboard_arrow_down,
                contentDescription = stringResource(R.string.player_close),
                onClick = actions.onClose,
                onImage = true,
            )
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp).semantics(mergeDescendants = true) { heading() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (source != null) {
                    Text(
                        stringResource(R.string.player_playing_from).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                    )
                    Text(
                        source,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (track != null) {
                MoreMenu(track, sleepTimer, actions)
            } else {
                Spacer(Modifier.width(48.dp))
            }
        }
    }
}

// ⋮: Share, Go to album, Go to artist, Up next, and the sleep timer's choices.
@Composable
private fun MoreMenu(track: Track, sleepTimer: SleepTimer?, actions: NowPlayingActions) {
    var open by remember { mutableStateOf(false) }
    var timerChoices by remember { mutableStateOf(false) }
    Box {
        BarIconButton(
            icon = R.drawable.ic_more_vert,
            contentDescription = stringResource(R.string.components_more_options),
            onClick = {
                timerChoices = false
                open = true
            },
            onImage = true,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun pick(action: () -> Unit) {
                open = false
                action()
            }
            if (!timerChoices) {
                MenuItem(R.string.player_share_song, R.drawable.ic_share) { pick(actions.onShare) }
                if (track.albumId != null) MenuItem(R.string.player_go_to_album, R.drawable.ic_album) { pick { actions.onOpenAlbum(track) } }
                if (track.artistId != null) MenuItem(R.string.player_go_to_artist, R.drawable.ic_artist) { pick { actions.onOpenArtist(track) } }
                MenuItem(R.string.player_up_next, R.drawable.ic_queue_music) { pick(actions.onOpenQueue) }
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        Text(
                            sleepTimer?.let { stringResource(R.string.player_sleep_timer_set, stringResource(it.label)) }
                                ?: stringResource(R.string.player_sleep_timer),
                        )
                    },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_bedtime), contentDescription = null) },
                    trailingIcon = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                    onClick = { timerChoices = true },
                )
            } else {
                SleepTimer.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label)) },
                        trailingIcon = if (option == sleepTimer) {
                            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else {
                            null
                        },
                        modifier = Modifier.semantics { selected = option == sleepTimer },
                        onClick = { pick { actions.onSleepTimer(option) } },
                    )
                }
                if (sleepTimer != null) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.player_sleep_turn_off)) },
                        onClick = { pick { actions.onSleepTimer(null) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(text)) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        onClick = onClick,
    )
}

// The title, the artist and album (each opens its page), and the heart. A new song's rise in.
@Composable
private fun TitleRow(state: PlayerState, liked: Boolean, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        AnimatedContent(
            targetState = state,
            contentKey = { it.track?.id },
            transitionSpec = {
                (fadeIn(tween(420, easing = Motion.EaseOut)) + slideInVertically(tween(420, easing = Motion.EaseOut)) { it / 6 })
                    .togetherWith(fadeOut(tween(Motion.FAST)))
            },
            modifier = Modifier.weight(1f),
            label = "title",
        ) { shown ->
            val song = shown.track ?: return@AnimatedContent
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.displaySmall.copy(lineHeight = 36.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Long titles shrink a little before they're cut short.
                    autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 32.sp, stepSize = 1.sp),
                    modifier = Modifier.semantics { heading() },
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val error = shown.error
                    if (error != null) {
                        Text(
                            error,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                            color = Palette.danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    } else {
                        ArtistAndAlbum(song, actions, Modifier.weight(1f, fill = false))
                    }
                    if (shown.onPreview) PreviewBadge()
                }
            }
        }
        LikeButton(liked = liked, onToggle = actions.onToggleLike)
    }
}

// "Okomi · Saltwater Letters": the artist's name opens their page, the album's opens the album.
@Composable
private fun ArtistAndAlbum(track: Track, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    val dim = Color.White.copy(alpha = 0.7f)
    val links = TextLinkStyles(style = SpanStyle(color = dim), pressedStyle = SpanStyle(color = Color.White))
    val text = buildAnnotatedString {
        if (track.artistId != null) {
            withLink(LinkAnnotation.Clickable("artist", links) { actions.onOpenArtist(track) }) { append(track.artist) }
        } else {
            append(track.artist)
        }
        val album = track.album
        if (!album.isNullOrEmpty()) {
            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.45f))) { append("  ·  ") }
            if (track.albumId != null) {
                withLink(LinkAnnotation.Clickable("album", links) { actions.onOpenAlbum(track) }) { append(album) }
            } else {
                append(album)
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
        color = dim,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

// The heart: orange and solid when liked, with a small bounce as it turns on.
@Composable
private fun LikeButton(liked: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    val bounce = remember { Animatable(1f) }
    var wasLiked by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        if (liked && !wasLiked) {
            bounce.animateTo(1.25f, tween(Motion.FAST, easing = Motion.EaseOut))
            bounce.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 600f))
        }
        wasLiked = liked
    }
    IconToggleButton(
        checked = liked,
        onCheckedChange = {
            haptics.toggle(it)
            onToggle()
        },
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            painter = painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
            contentDescription = stringResource(R.string.player_like),
            tint = if (liked) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.size(28.dp).graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            },
        )
    }
}

// The scrubber, shuffle · previous · play/pause · next · repeat, then Lyrics · Play on · Share · Up next.
@Composable
private fun Controls(
    state: PlayerState,
    queue: QueueState,
    position: () -> Double,
    hasLyrics: Boolean,
    lyricsOn: Boolean,
    queueOpen: Boolean,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    Column(modifier) {
        Scrubber(position = position, lengthSec = state.lengthSec, onSeek = actions.onSeek)
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val dim = Color.White.copy(alpha = 0.7f)
            val accent = MaterialTheme.colorScheme.primary
            ToggleIcon(
                icon = R.drawable.ic_shuffle,
                label = stringResource(if (queue.shuffle) R.string.player_shuffle_on else R.string.player_shuffle_off),
                on = queue.shuffle,
                tint = if (queue.shuffle) accent else dim,
                onClick = {
                    haptics.toggle(!queue.shuffle)
                    actions.onToggleShuffle()
                },
            )
            SkipButton(R.drawable.ic_skip_previous_filled, stringResource(R.string.player_previous)) {
                haptics.tap()
                actions.onPrevious()
            }
            PlayButton(state.status) {
                haptics.tap()
                actions.onToggle()
            }
            SkipButton(R.drawable.ic_skip_next_filled, stringResource(R.string.player_next)) {
                haptics.tap()
                actions.onNext()
            }
            ToggleIcon(
                icon = if (queue.repeat == RepeatMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                label = stringResource(
                    when (queue.repeat) {
                        RepeatMode.OFF -> R.string.player_repeat_off
                        RepeatMode.ALL -> R.string.player_repeat_all
                        RepeatMode.ONE -> R.string.player_repeat_one
                    },
                ),
                on = queue.repeat != RepeatMode.OFF,
                tint = if (queue.repeat == RepeatMode.OFF) dim else accent,
                onClick = {
                    haptics.select()
                    actions.onCycleRepeat()
                },
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ActionButton(
                icon = if (lyricsOn) R.drawable.ic_lyrics_filled else R.drawable.ic_lyrics,
                label = stringResource(R.string.player_lyrics),
                on = lyricsOn,
                dimmed = !hasLyrics,
                onClick = {
                    if (hasLyrics) haptics.toggle(!lyricsOn)
                    actions.onToggleLyrics()
                },
            )
            ActionButton(R.drawable.ic_speaker_group, stringResource(R.string.player_output), onClick = actions.onOutput)
            ActionButton(R.drawable.ic_share, stringResource(R.string.player_share), onClick = actions.onShare)
            ActionButton(
                R.drawable.ic_queue_music,
                stringResource(R.string.player_up_next),
                on = queueOpen,
                onClick = {
                    haptics.tap()
                    actions.onOpenQueue()
                },
            )
        }
    }
}

// Shuffle or repeat: orange while on.
@Composable
private fun ToggleIcon(@DrawableRes icon: Int, label: String, on: Boolean, tint: Color, onClick: () -> Unit) {
    val colour by animateColorAsState(tint, Motion.rezo(), label = "toggle")
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics {
            contentDescription = label
            selected = on
        },
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colour, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SkipButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(60.dp)) {
        Icon(painterResource(icon), contentDescription = label, tint = Color.White, modifier = Modifier.size(40.dp))
    }
}

// The big orange play/pause. It shrinks a little while pressed; a spinner shows while the song loads.
@Composable
private fun PlayButton(status: PlaybackStatus, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(160, easing = Motion.EaseOut), label = "press")
    val label = playLabel(status)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interaction,
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (status == PlaybackStatus.LOADING) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
            } else {
                Icon(painterResource(playIcon(status)), contentDescription = null, modifier = Modifier.size(36.dp))
            }
        }
    }
}

// A 48×40 pill in the actions row. "On" is an orange icon on an orange tint. [dimmed] still taps
// (to say why it's off).
@Composable
private fun ActionButton(
    @DrawableRes icon: Int,
    label: String,
    on: Boolean = false,
    dimmed: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val background by animateColorAsState(if (on) accent.copy(alpha = 0.16f) else Color.Transparent, Motion.rezo(), label = "action")
    val tint by animateColorAsState(if (on) accent else Color.White.copy(alpha = 0.72f), Motion.rezo(), label = "action tint")
    Box(
        Modifier
            .size(width = 56.dp, height = 48.dp)
            .padding(vertical = 4.dp)
            .background(background, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                if (on) selected = true
            }
            .alpha(if (dimmed) 0.3f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

// The next song at the bottom: tap to play it, swipe up (or tap the arrow) for the whole queue.
@Composable
private fun UpNextBar(
    next: UpNext,
    findingMore: Boolean,
    onPlay: (UpNext) -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    Surface(
        onClick = {
            haptics.tap()
            onPlay(next)
        },
        shape = RoundedCornerShape(Radius.card),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = Color.White,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            // Swiping up opens the queue. Only upward drags are taken: a downward one is left
            // for the screen, which closes.
            .pointerInput(Unit) {
                val openAt = with(density) { 24.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var total = 0f
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        if (overSlop < 0) {
                            change.consume()
                            total = overSlop
                        }
                    }
                    if (start != null) {
                        verticalDrag(start.id) { change ->
                            total += change.positionChange().y
                            change.consume()
                        }
                        if (total < -openAt) onOpenQueue()
                    }
                }
            },
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (next) {
                is UpNext.Song -> Artwork(
                    next.item.track.image,
                    contentDescription = null,
                    shape = ArtworkShape.rounded(10.dp),
                    modifier = Modifier.size(44.dp),
                )
                else -> Box(
                    Modifier.size(44.dp).background(Palette.surfaceActive, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (next is UpNext.Shuffling) {
                        Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    } else if (findingMore) {
                        CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(painterResource(R.drawable.ic_queue_music), contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.player_up_next).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                )
                val line = when (next) {
                    is UpNext.Song -> buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(next.item.track.title) }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.65f))) { append(" · ${next.item.track.artist}") }
                    }
                    is UpNext.Shuffling -> buildAnnotatedString {
                        append(stringResource(R.string.player_shuffling, next.listName.ifEmpty { stringResource(R.string.player_queue_your_picks) }))
                    }
                    UpNext.Nothing -> buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.65f))) {
                            append(stringResource(if (findingMore) R.string.player_finding_more else R.string.player_end_of_list))
                        }
                    }
                }
                Text(line, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onOpenQueue) {
                Icon(
                    painterResource(R.drawable.ic_keyboard_arrow_up),
                    contentDescription = stringResource(R.string.player_open_queue),
                    tint = Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun NowPlayingPreview() {
    RezoTheme {
        PreviewArtwork {
            NowPlayingContent(
                state = PlayerSamples.playing,
                queue = PlayerSamples.queue,
                position = { 79.0 },
                liked = true,
                hasLyrics = true,
                lyricsOn = false,
                actions = NowPlayingActions(),
            )
        }
    }
}
