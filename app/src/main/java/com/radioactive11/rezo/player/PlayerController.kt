package com.radioactive11.rezo.player

import android.app.Application
import android.content.ComponentName
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.Notices
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.Artwork
import com.radioactive11.rezo.data.model.Track
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// The app's one music player (the iPhone app's Player.swift, rezo-web's PlayerProvider). Audio:
// the song's own stream link when the API gave one (top songs), otherwise
// GET /api/v1/tracks/stream, falling back to the 30-second preview if the stream fails. Stream
// links run out after about 12 hours, so a failing stream first gets a fresh link (at most twice).
// What plays next: PlayQueue. When it's nearly out: SimilarSongs. A suggested song that won't play
// at all is skipped; any other shows an error.
//
// It keeps playing in the background: PlaybackService puts it in a media session, which gives it
// the notification, the lock screen and headphone controls. ExoPlayer pauses for phone calls and
// when headphones are unplugged, and asks other apps to be quiet (audio focus).
//
// Use it from the main thread only (screens and ViewModels do).
class PlayerController(
    private val context: Application,
    private val api: RezoApi,
    private val notices: Notices,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _queue = MutableStateFlow(QueueState())
    val queue: StateFlow<QueueState> = _queue.asStateFlow()

    // Seconds into the song, updated four times a second while playing (and on every seek). For
    // a smooth progress bar or lyrics that follow along frame by frame, read currentPositionSec()
    // on each frame instead.
    private val _position = MutableStateFlow(0.0)
    val position: StateFlow<Double> = _position.asStateFlow()

    private val queueModel = PlayQueue()
    private val similar = SimilarSongs(api, scope)
    private val lyricsLoader = LyricsLoader(api)

    private var status = PlaybackStatus.IDLE
    private var error: String? = null
    private var onPreview = false
    private var elapsedSec = 0.0
    private val smoothPosition = SmoothPosition()
    private var durationSec = 0.0
    private var findingMore = false
    private var sleepTimer: SleepTimer? = null
    private var sleepJob: Job? = null
    private var tickJob: Job? = null

    // Suggested songs skipped in a row because they wouldn't play.
    private var skips = 0

    // Bumped by every start(); a slower, older start() gives up when it sees a newer one.
    private var request = 0

    // Bumped whenever the user picks something, so a wait for autoplay's songs is dropped.
    private var autoplayRequest = 0

    // True while a stream link is being fetched (the audio is stopped, but it isn't "paused").
    private var fetching = false

    // The song whose full stream is loaded (null on a preview), and how many fresh links it has had.
    private data class Stream(val amId: String, val refreshes: Int)

    private var stream: Stream? = null

    // The preview to fall back to if the stream fails.
    private var fallback: String? = null

    // ExoPlayer and the session's view of it, made the first time something plays.
    private val exoLazy = lazy(LazyThreadSafetyMode.NONE) { buildExoPlayer() }
    private val exo: ExoPlayer by exoLazy
    private val sessionPlayerLazy = lazy(LazyThreadSafetyMode.NONE) { QueuePlayer(exo, this) }

    // The connection that keeps PlaybackService (and so the notification) alive while there's music.
    private var service: ListenableFuture<MediaController>? = null

    init {
        similar.onFound = { tracks -> editQueue { addSuggestions(tracks) } }
        similar.onFinding = { on ->
            findingMore = on
            publish()
        }
    }

    val track: Track? get() = queueModel.nowPlaying?.track

    // MARK: - Controls

    // Plays `tracks[index]`, then the rest of the list. `from` says where it's playing from ("Top
    // songs · SZA"); Up next shows it. Tapping the song that's on pauses or resumes it.
    fun play(tracks: List<Track>, index: Int, from: String) {
        if (index !in tracks.indices) return
        if (track?.id == tracks[index].id) {
            toggle()
            return
        }
        // A new list: what autoplay found for the old one no longer fits.
        similar.reset()
        play(editQueue { play(tracks, index, from) })
    }

    // Play or Shuffle from a menu or a page's buttons: the list from its first song (or a random
    // one, with shuffle on), even if that song is the one playing.
    fun startList(tracks: List<Track>, shuffled: Boolean, from: String) {
        if (tracks.isEmpty()) return
        val index = if (shuffled) tracks.indices.random() else 0
        similar.reset()
        play(
            editQueue {
                shuffle = shuffled
                play(tracks, index, from)
            },
        )
    }

    fun toggle() {
        when (status) {
            PlaybackStatus.PLAYING -> pause()
            PlaybackStatus.LOADING -> Unit
            PlaybackStatus.IDLE, PlaybackStatus.PAUSED, PlaybackStatus.FAILED -> resume()
        }
    }

    fun resume() {
        val track = track ?: return
        // It plays as soon as its audio link arrives.
        if (fetching) return
        if (status == PlaybackStatus.FAILED || !exoHasTrack()) {
            start(track)
            return
        }
        if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
        if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0)
        exo.play()
    }

    fun pause() {
        if (exoLazy.isInitialized()) exo.pause()
    }

    fun next() {
        when (val step = editQueue { advance() }) {
            is PlayQueue.Step.Play -> play(step.item)
            PlayQueue.Step.Restart -> restart()
            PlayQueue.Step.NeedsAutoplay -> runAutoplay(atEnd = false)
            PlayQueue.Step.End -> notices.show(context.getString(R.string.engine_end_of_list))
        }
    }

    // Restarts the song if it's more than 3 seconds in, otherwise goes back one.
    fun previous() {
        val (item, restart) = editQueue { goBack(currentPositionSec()) } ?: return
        if (restart) restart() else play(item)
    }

    // Jumps to `seconds` into the song.
    fun seek(seconds: Double) {
        val target = maxOf(0.0, if (durationSec > 0) minOf(seconds, durationSec) else seconds)
        elapsedSec = target
        smoothPosition.reset()
        if (exoLazy.isInitialized() && !fetching) exo.seekTo((target * 1000).toLong())
        publish()
    }

    // How far into the song it is right now, from the audio, moving smoothly from frame to frame
    // (smoother than `position`, for lyrics that follow along frame by frame).
    fun currentPositionSec(): Double {
        val live = !fetching && status != PlaybackStatus.FAILED && exoHasTrack()
        if (!live) {
            smoothPosition.reset()
            return elapsedSec
        }
        val ms = smoothPosition.at(
            reportedMs = maxOf(exo.currentPosition, 0L),
            playing = exo.isPlaying,
            speed = exo.playbackParameters.speed,
            nowNanos = SystemClock.elapsedRealtimeNanos(),
        )
        val seconds = ms / 1000.0
        // Running ahead between updates mustn't carry it past the end.
        return if (durationSec > 0) minOf(seconds, durationSec) else seconds
    }

    // ExoPlayer holds the song that's on (not the one before it, nor nothing).
    private fun exoHasTrack(): Boolean {
        val track = track ?: return false
        return exoLazy.isInitialized() && exo.currentMediaItem?.mediaId == track.id
    }

    // Stops and forgets everything (on sign out).
    fun stop() {
        request += 1
        autoplayRequest += 1
        similar.reset()
        skips = 0
        fetching = false
        sleepJob?.cancel()
        sleepJob = null
        sleepTimer = null
        if (exoLazy.isInitialized()) {
            exo.stop()
            exo.clearMediaItems()
        }
        editQueue { clear() }
        status = PlaybackStatus.IDLE
        error = null
        onPreview = false
        elapsedSec = 0.0
        durationSec = 0.0
        publish()
        service?.let(MediaController::releaseFuture)
        service = null
    }

    // MARK: - The queue

    // "Play next": first in the user's queue. With nothing playing, it just plays.
    fun playNext(track: Track) {
        if (this.track == null) return play(listOf(track), 0, "")
        editQueue { addNext(track) }
        notices.show(context.getString(R.string.engine_playing_next))
    }

    // "Add to queue": last in the user's queue. With nothing playing, it just plays.
    fun addToQueue(track: Track) {
        if (this.track == null) return play(listOf(track), 0, "")
        editQueue { add(track) }
        notices.show(context.getString(R.string.engine_added_to_queue))
    }

    // A whole album or playlist with "Play next", in its own order. With nothing playing, it plays
    // from `from`.
    fun playNext(tracks: List<Track>, from: String) {
        val first = tracks.firstOrNull() ?: return
        if (track == null) return startList(tracks, shuffled = false, from = from)
        if (tracks.size == 1) return playNext(first)
        editQueue { tracks.asReversed().forEach { addNext(it) } }
        notices.show(context.getString(R.string.engine_playing_next))
    }

    // A whole album or playlist, last in the user's queue.
    fun addToQueue(tracks: List<Track>, from: String) {
        val first = tracks.firstOrNull() ?: return
        if (track == null) return startList(tracks, shuffled = false, from = from)
        if (tracks.size == 1) return addToQueue(first)
        editQueue { tracks.forEach { add(it) } }
        notices.show(context.getString(R.string.engine_added_to_queue))
    }

    // Song radio for the song that's on: it keeps playing, and `tracks` come after it (instead of
    // what autoplay found).
    fun continueWith(tracks: List<Track>, from: String) {
        if (tracks.isEmpty()) return
        autoplayRequest += 1
        similar.reset()
        editQueue { continueWith(tracks, from) }
    }

    // Tapping a song in "In your queue": the ones above it are skipped.
    fun jumpToQueued(id: String) {
        editQueue { jumpToQueued(id) }?.let(::play)
    }

    // Tapping a song in "Played": back to it; the songs after it come next again.
    fun jumpToPlayed(id: String) {
        editQueue { jumpToPlayed(id) }?.let(::play)
    }

    // Tapping a song in "Next from": it clears "In your queue" and skips the ones above it.
    fun jumpToRemaining(id: String) {
        editQueue { jumpToRemaining(id) }?.let(::play)
    }

    // Tapping a song in "Autoplay · similar songs": everything above it is skipped.
    fun jumpToSuggested(id: String) {
        editQueue { jumpToSuggested(id) }?.let(::play)
    }

    // A queue song's menu: Play now.
    fun playNow(id: String) {
        when {
            queueModel.upNext.any { it.id == id } -> jumpToQueued(id)
            queueModel.remaining.any { it.id == id } -> jumpToRemaining(id)
            else -> jumpToSuggested(id)
        }
    }

    // A queue song's menu: Move to top (first in "In your queue").
    fun moveToTop(id: String) {
        editQueue { moveToTop(id) }
        notices.show(context.getString(R.string.engine_moved_to_top))
    }

    // A queue song's menu: Remove from queue. Gives back what puts it where it was (for Undo), or
    // null when it wasn't there.
    fun removeFromQueue(id: String): (() -> Unit)? {
        val removed = editQueue { remove(id) } ?: return null
        return { editQueue { restore(removed) } }
    }

    // A "Next from" song or a suggestion moves into "In your queue".
    fun promote(id: String) = editQueue { promote(id) }

    // Swiped out of "In your queue".
    fun removeQueued(id: String) = editQueue { removeQueued(id) }

    // Dragged within "In your queue": from position `from` to `to` (positions in QueueState.upNext).
    fun moveQueued(from: Int, to: Int) = editQueue { moveQueued(from, to) }

    fun clearQueued() = editQueue { clearQueued() }

    fun toggleShuffle() = editQueue { shuffle = !shuffle }

    fun setShuffle(on: Boolean) = editQueue { shuffle = on }

    // Off → all → one → off. Repeat keeps the queue going: autoplay stops, and asks again once
    // repeat is off.
    fun cycleRepeat() {
        editQueue { cycleRepeat() }
        if (queueModel.keepsGoing) similar.reset()
    }

    fun setAutoplay(on: Boolean) {
        if (!on) similar.reset()
        editQueue { setAutoplay(on) }
    }

    // MARK: - Sleep timer

    // Sets the timer (or turns it off, with null). Picking a new time starts it again.
    fun setSleepTimer(timer: SleepTimer?) {
        sleepJob?.cancel()
        sleepJob = null
        sleepTimer = timer
        publish()
        val seconds = timer?.seconds
        when {
            timer == null -> notices.show(context.getString(R.string.engine_sleep_off))
            seconds == null -> notices.show(context.getString(R.string.engine_sleep_end_of_song))
            else -> {
                sleepJob = scope.launch {
                    delay(seconds * 1000)
                    sleepJob = null
                    sleepTimer = null
                    pause()
                    publish()
                }
                notices.show(context.getString(R.string.engine_sleep_in, context.getString(timer.label)))
            }
        }
    }

    // MARK: - Lyrics

    // A song's lyrics, loaded once per session.
    suspend fun lyrics(amId: String): LyricsState = lyricsLoader.load(amId)

    // The lyrics of whatever's playing: Loading, then Ready or Unavailable, again for each new
    // song. Loads only while collected (Now Playing showing).
    @OptIn(ExperimentalCoroutinesApi::class)
    val currentLyrics: Flow<LyricsState> = state.map { it.track?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) {
            flowOf<LyricsState>(LyricsState.Unavailable)
        } else {
            flow<LyricsState> {
                emit(LyricsState.Loading)
                emit(lyricsLoader.load(id))
            }
        }
    }

    // MARK: - For PlaybackService

    // The player the media session wraps.
    internal fun sessionPlayer(): Player = sessionPlayerLazy.value

    // What the session should show instead of ExoPlayer's own song: the song that's on while its
    // audio link is fetched (loading), or after it failed (paused). Null when ExoPlayer has it.
    internal fun standIn(): QueuePlayer.StandIn? {
        val track = track ?: return null
        if (!fetching && status != PlaybackStatus.FAILED && exoHasTrack()) return null
        return QueuePlayer.StandIn(
            item = mediaItem(track, uri = null),
            loading = fetching,
            positionMs = (elapsedSec * 1000).toLong(),
            durationMs = (durationSec * 1000).toLong().takeIf { it > 0 },
        )
    }

    // MARK: - Moving through the queue

    private fun play(item: QueueItem) {
        autoplayRequest += 1
        start(item.track)
    }

    // The current song from the top.
    private fun restart() {
        val track = track ?: return
        if (fetching) return
        if (status == PlaybackStatus.FAILED || !exoHasTrack()) {
            start(track)
            return
        }
        seek(0.0)
        resume()
    }

    // The song finished: on to the next one. At the very end it goes back to the start of this
    // one, paused, so Play plays it again.
    private fun songEnded() {
        // The sleep timer said "End of song": it stops here, back at the start of the song.
        if (sleepTimer == SleepTimer.END_OF_SONG) {
            sleepTimer = null
            stopAtEnd()
            return
        }
        when (val step = editQueue { advance() }) {
            is PlayQueue.Step.Play -> play(step.item)
            PlayQueue.Step.Restart -> restart()
            PlayQueue.Step.NeedsAutoplay -> runAutoplay(atEnd = true)
            PlayQueue.Step.End -> stopAtEnd()
        }
    }

    // Nothing more to play: back to the start of this song, paused, so Play plays it again.
    private fun stopAtEnd() {
        pause()
        seek(0.0)
    }

    // The queue ran out with no similar songs in it yet (the answer was slow, or empty): wait for
    // them, then carry on. Songs the user queues meanwhile still play first. `atEnd`: the song
    // finished (rather than Next being pressed).
    private fun runAutoplay(atEnd: Boolean) {
        autoplayRequest += 1
        val request = autoplayRequest
        scope.launch {
            similar.fill(queueModel)
            if (request != autoplayRequest) return@launch
            when (val step = editQueue { advance() }) {
                is PlayQueue.Step.Play -> play(step.item)
                PlayQueue.Step.Restart -> restart()
                PlayQueue.Step.NeedsAutoplay, PlayQueue.Step.End -> {
                    notices.show(context.getString(R.string.engine_end_of_list))
                    if (atEnd) stopAtEnd()
                }
            }
        }
    }

    // MARK: - Loading

    // Loads and plays `track` from the start.
    private fun start(track: Track) {
        connectService()
        request += 1
        val request = request
        // Set before stopping, so the events stopping sends aren't taken for a pause.
        fetching = true
        status = PlaybackStatus.LOADING
        stream = null
        fallback = null
        error = null
        onPreview = false
        elapsedSec = 0.0
        durationSec = track.durationSec ?: 0.0
        exo.stop()
        publish()

        scope.launch {
            var url = track.streamUrl
            var fullSong = true
            if (url == null) {
                url = try {
                    api.streamUrl(track.id)
                } catch (_: ApiError) {
                    fullSong = false
                    track.previewUrl
                }
            }
            if (request != this@PlayerController.request) return@launch
            fetching = false
            if (url == null) return@launch fail()
            if (fullSong) {
                stream = Stream(track.id, 0)
                fallback = track.previewUrl
            }
            onPreview = !fullSong
            load(url, atSec = 0.0)
        }
    }

    private fun load(url: String, atSec: Double) {
        val track = track ?: return
        exo.setMediaItem(mediaItem(track, url), (atSec * 1000).toLong())
        exo.prepare()
        exo.play()
        publish()
    }

    // The audio can't play: get a fresh link and carry on from the same spot, else try the
    // preview, else say so.
    private fun streamFailed() {
        if (fetching) return
        val current = stream
        if (current == null || current.refreshes >= MAX_REFRESHES) return usePreviewOrFail()
        stream = current.copy(refreshes = current.refreshes + 1)
        val at = currentPositionSec()
        val request = request
        elapsedSec = at
        status = PlaybackStatus.LOADING
        fetching = true
        publish()
        scope.launch {
            val url = try {
                api.streamUrl(current.amId, fresh = true)
            } catch (_: ApiError) {
                null
            }
            if (request != this@PlayerController.request) return@launch
            fetching = false
            if (url != null) load(url, at) else usePreviewOrFail()
        }
    }

    private fun usePreviewOrFail() {
        stream = null
        val preview = fallback ?: return fail()
        fallback = null
        onPreview = true
        elapsedSec = 0.0
        load(preview, atSec = 0.0)
    }

    private fun fail() {
        status = PlaybackStatus.FAILED
        error = context.getString(R.string.engine_play_failed)
        exo.stop()
        exo.clearMediaItems()
        publish()
        // A suggested song that won't play at all is skipped (a few in a row at most); any other
        // stays on, showing the error.
        if (queueModel.nowPlaying?.suggested == true && queueModel.repeatMode != RepeatMode.ONE && skips < MAX_SKIPS) {
            skips += 1
            next()
        }
    }

    private fun mediaItem(track: Track, uri: String?): MediaItem = MediaItem.Builder()
        .setMediaId(track.id)
        .apply { if (uri != null) setUri(uri) }
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setArtworkUri(Artwork.url(track.image, ARTWORK_PIXELS)?.toUri())
                .setDurationMs(track.durationSec?.let { (it * 1000).toLong() })
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsPlayable(true)
                .build(),
        )
        .build()

    // MARK: - Following the audio

    private fun buildExoPlayer(): ExoPlayer = ExoPlayer.Builder(context)
        // Music: ExoPlayer asks other apps to be quiet while it plays, and pauses for calls.
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        // Unplugged headphones (or a Bluetooth speaker that drops) pause the music.
        .setHandleAudioBecomingNoisy(true)
        // Keeps the phone (and Wi-Fi) awake enough to stream with the screen off.
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()
        .also { it.addListener(exoListener) }

    private val exoListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && !fetching && exo.mediaItemCount > 0) songEnded()
        }

        override fun onPlayerError(error: PlaybackException) = streamFailed()

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)) updateDuration()
            if (events.containsAny(
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                )
            ) {
                statusChanged()
            }
        }
    }

    private fun statusChanged() {
        if (track == null || status == PlaybackStatus.FAILED) return
        when {
            exo.isPlaying -> {
                status = PlaybackStatus.PLAYING
                skips = 0
            }
            exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING -> status = PlaybackStatus.LOADING
            !fetching -> status = PlaybackStatus.PAUSED
        }
        if (!fetching) elapsedSec = currentPositionSec()
        publish()
    }

    // The audio's own length, once it's known, when it differs from the list's.
    private fun updateDuration() {
        if (fetching || !exoHasTrack()) return
        val length = exo.duration
        if (length == C.TIME_UNSET || length <= 0) return
        val seconds = length / 1000.0
        if (abs(seconds - durationSec) > 0.5) {
            durationSec = seconds
            publish()
        }
    }

    // Four times a second while playing: where it is.
    private fun tick() {
        elapsedSec = currentPositionSec()
        _position.value = elapsedSec
    }

    // MARK: - Publishing

    // Runs `edit` on the queue, then shows the change and lets autoplay see whether the queue is
    // nearly out.
    private fun <T> editQueue(edit: PlayQueue.() -> T): T {
        val result = queueModel.edit()
        _queue.value = queueModel.snapshot()
        similar.prefetch(queueModel)
        publish()
        return result
    }

    private fun publish() {
        _state.value = PlayerState(
            track = track,
            status = status,
            error = error,
            onPreview = onPreview,
            durationSec = durationSec,
            findingMore = findingMore,
            sleepTimer = sleepTimer,
        )
        _position.value = elapsedSec
        if (status == PlaybackStatus.PLAYING) startTicking() else stopTicking()
        if (sessionPlayerLazy.isInitialized()) sessionPlayerLazy.value.refresh()
    }

    private fun startTicking() {
        if (tickJob != null) return
        tickJob = scope.launch {
            while (isActive) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    // Binds PlaybackService, which puts the player in a media session. Once something plays, the
    // session shows the notification and keeps the music going in the background.
    private fun connectService() {
        if (service != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        service = MediaController.Builder(context, token).buildAsync()
    }

    private companion object {
        // Fresh stream links one song may ask for before falling back, so a file that's broken
        // partway can't keep asking.
        const val MAX_REFRESHES = 2

        // Suggested songs that won't play skipped in a row, at most.
        const val MAX_SKIPS = 3

        const val TICK_MS = 250L

        // The notification's and lock screen's cover: Android shows it at most 320dp wide, which
        // is 960 pixels on the sharpest screens.
        const val ARTWORK_PIXELS = 960
    }
}
