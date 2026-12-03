package com.radioactive11.rezo.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

// The player the media session (notification, lock screen, headphones, watch, car) sees. ExoPlayer
// only ever holds the one song that's on; the queue lives in PlayerController, like the iPhone app.
// So this wraps ExoPlayer and:
// - always offers Next and Previous, and sends them (and Play, Pause and seeking) to
//   PlayerController, which knows the queue and the 3-second rule for Previous;
// - while the next song's audio link is being fetched (or after a song failed), shows that song
//   instead of whatever ExoPlayer still holds: loading, or paused. Without this the notification
//   would show the old song, or vanish, between songs.
@OptIn(UnstableApi::class)
internal class QueuePlayer(player: Player, private val controller: PlayerController) : ForwardingSimpleBasePlayer(player) {

    // What to show in place of ExoPlayer's own song.
    class StandIn(val item: MediaItem, val loading: Boolean, val positionMs: Long, val durationMs: Long?)

    // PlayerController's state changed: read it again.
    fun refresh() = invalidateState()

    override fun getState(): State {
        val state = super.getState()
        val commands = state.availableCommands.buildUpon()
            .addAll(
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            )
            .build()
        val standIn = controller.standIn() ?: return state.buildUpon().setAvailableCommands(commands).build()

        val song = MediaItemData.Builder("stand-in:${standIn.item.mediaId}")
            .setMediaItem(standIn.item)
            .setDurationUs(standIn.durationMs?.let { it * 1000 } ?: C.TIME_UNSET)
            .build()
        return state.buildUpon()
            .setAvailableCommands(commands)
            .setPlaylist(listOf(song))
            .setCurrentMediaItemIndex(0)
            .setContentPositionMs(standIn.positionMs)
            .setContentBufferedPositionMs(PositionSupplier.getConstant(standIn.positionMs))
            .setTotalBufferedDurationMs(PositionSupplier.ZERO)
            .setPlaybackState(if (standIn.loading) Player.STATE_BUFFERING else Player.STATE_READY)
            .setPlayWhenReady(standIn.loading, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackSuppressionReason(Player.PLAYBACK_SUPPRESSION_REASON_NONE)
            .setPlayerError(null)
            .setIsLoading(false)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) controller.resume() else controller.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> controller.next()
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> controller.previous()
            else -> controller.seek(if (positionMs == C.TIME_UNSET) 0.0 else positionMs / 1000.0)
        }
        return Futures.immediateVoidFuture()
    }

    // A "stop" from a controller pauses: the song stays on, ready to play again.
    override fun handleStop(): ListenableFuture<*> {
        controller.pause()
        return Futures.immediateVoidFuture()
    }
}
