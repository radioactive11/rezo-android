package com.radioactive11.rezo.player

import com.radioactive11.rezo.data.model.Track
import java.util.UUID

// A song's place in the queue. The same song can be queued twice, so each place has its own id.
data class QueueItem(
    val track: Track,
    // Autoplay picked it, not the user.
    val suggested: Boolean = false,
    val id: String = UUID.randomUUID().toString(),
)

enum class RepeatMode { OFF, ALL, ONE }

// The queue as screens show it (Up next). Order of play: `upNext` ("In your queue"), then
// `remaining` ("Next from: `contextName`"), then `suggested` ("Autoplay · similar songs").
data class QueueState(
    val nowPlaying: QueueItem? = null,
    // Oldest first, up to 50.
    val history: List<QueueItem> = emptyList(),
    // "In your queue": songs the user added with Play next / Add to queue.
    val upNext: List<QueueItem> = emptyList(),
    // Where the songs come from ("Top 100: Global", "Top songs · SZA"…). Empty when autoplay took
    // over, or for a single song.
    val contextName: String = "",
    // What's left of that list.
    val remaining: List<QueueItem> = emptyList(),
    // "Autoplay · similar songs": they play once the list is done.
    val suggested: List<QueueItem> = emptyList(),
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val autoplay: Boolean = true,
)

// What plays next, as on rezo-web (lib/player/queue.ts) and the iPhone app (PlayQueue.swift).
// Order of play: "In your queue" (songs the user added with Play next / Add to queue) first, then
// the rest of the list the current song was played from ("Next from: …"), then autoplay's similar
// songs (which SimilarSongs adds as soon as the queue is nearly out).
// "Previous" restarts the song if it's more than 3 seconds in, otherwise goes back one.
// Not thread-safe: PlayerController uses it on the main thread only.
internal class PlayQueue {
    // What to do after a move.
    sealed interface Step {
        // Play this from the start.
        data class Play(val item: QueueItem) : Step

        // Start the current song over.
        data object Restart : Step

        // Nothing left: wait for similar songs (autoplay is on).
        data object NeedsAutoplay : Step

        // Nothing left, and autoplay is off.
        data object End : Step
    }

    // A song taken out of the queue, and where it was, so Undo can put it back.
    class Removed(val item: QueueItem, val place: Place, val index: Int) {
        enum class Place { UP_NEXT, REMAINING, SUGGESTED }
    }

    // Oldest first.
    val history = mutableListOf<QueueItem>()
    var nowPlaying: QueueItem? = null
        private set

    // "In your queue".
    val upNext = mutableListOf<QueueItem>()

    // Where the songs come from, the whole list (so repeat can start it over) and what's left of it.
    var contextName = ""
        private set
    var contextTracks = listOf<Track>()
        private set
    val remaining = mutableListOf<QueueItem>()

    // "Autoplay · similar songs": they play once the list is done.
    val suggested = mutableListOf<QueueItem>()
    var shuffle = false
    var repeatMode = RepeatMode.OFF
        private set
    var autoplay = true
        private set

    // Repeat keeps the queue going for ever, so it never runs out.
    val keepsGoing: Boolean
        get() = repeatMode == RepeatMode.ONE || (repeatMode == RepeatMode.ALL && contextTracks.isNotEmpty())

    // Songs still to play after the current one before the queue runs out.
    val songsLeft: Int get() = upNext.size + remaining.size + suggested.size

    fun snapshot() = QueueState(
        nowPlaying = nowPlaying,
        history = history.toList(),
        upNext = upNext.toList(),
        contextName = contextName,
        remaining = remaining.toList(),
        suggested = suggested.toList(),
        shuffle = shuffle,
        repeat = repeatMode,
        autoplay = autoplay,
    )

    // Plays `tracks[index]`; the songs after it come next. The user's own queue is kept.
    fun play(tracks: List<Track>, index: Int, name: String): QueueItem {
        pushHistory()
        val item = QueueItem(tracks[index])
        nowPlaying = item
        contextName = name
        contextTracks = tracks
        remaining.replaceWith(tracks.drop(index + 1).map { QueueItem(it) })
        // Found for the old list.
        suggested.clear()
        return item
    }

    // The song ended or "Next" was pressed.
    fun advance(): Step {
        if (nowPlaying == null) return Step.End
        if (repeatMode == RepeatMode.ONE) return Step.Restart

        if (upNext.isNotEmpty()) {
            pushHistory()
            return Step.Play(upNext.removeAt(0).also { nowPlaying = it })
        }

        if (remaining.isEmpty() && repeatMode == RepeatMode.ALL) {
            remaining.replaceWith(contextTracks.map { QueueItem(it) })
        }
        if (remaining.isNotEmpty()) {
            pushHistory()
            val at = if (shuffle) remaining.indices.random() else 0
            return Step.Play(remaining.removeAt(at).also { nowPlaying = it })
        }

        // The list is done: autoplay's songs take over, and the list is left behind.
        if (suggested.isNotEmpty()) {
            pushHistory()
            val item = suggested.removeAt(0)
            nowPlaying = item
            leaveList()
            return Step.Play(item)
        }
        return if (autoplay) Step.NeedsAutoplay else Step.End
    }

    // "Previous": the song to play, and whether it's the current one starting over. The current
    // song goes back to the top of "In your queue" (or of the suggestions, if it was one).
    fun goBack(elapsedSec: Double): Pair<QueueItem, Boolean>? {
        val current = nowPlaying ?: return null
        if (elapsedSec > RESTART_AFTER_SEC || history.isEmpty()) return current to true
        val previous = history.removeAt(history.lastIndex)
        if (current.suggested) suggested.add(0, current) else upNext.add(0, current)
        nowPlaying = previous
        return previous to false
    }

    // Tapping a song in "Played": back to it, as pressing Previous that many times would. The song
    // that's on and the ones played after it go back to the top of "In your queue" (or of the
    // suggestions, for autoplay's), in the order they played.
    fun jumpToPlayed(id: String): QueueItem? {
        val i = history.indexOfFirst { it.id == id }
        if (i < 0) return null
        val current = nowPlaying ?: return null
        val later = history.subList(i + 1, history.size).toList() + current
        val item = history[i]
        history.subList(i, history.size).clear()
        upNext.addAll(0, later.filter { !it.suggested })
        suggested.addAll(0, later.filter { it.suggested })
        nowPlaying = item
        return item
    }

    // Tapping a song in "In your queue": the ones above it are skipped.
    fun jumpToQueued(id: String): QueueItem? {
        val i = upNext.indexOfFirst { it.id == id }
        if (i < 0) return null
        pushHistory()
        val item = upNext[i]
        nowPlaying = item
        upNext.subList(0, i + 1).clear()
        return item
    }

    // Tapping a song in "Next from": it clears "In your queue" and skips the ones above it.
    fun jumpToRemaining(id: String): QueueItem? {
        val i = remaining.indexOfFirst { it.id == id }
        if (i < 0) return null
        pushHistory()
        val item = remaining[i]
        nowPlaying = item
        upNext.clear()
        remaining.subList(0, i + 1).clear()
        return item
    }

    // Tapping a song in "Autoplay · similar songs": everything above it is skipped (the user's
    // queue, the rest of the list, earlier suggestions).
    fun jumpToSuggested(id: String): QueueItem? {
        val i = suggested.indexOfFirst { it.id == id }
        if (i < 0) return null
        pushHistory()
        val item = suggested[i]
        nowPlaying = item
        upNext.clear()
        leaveList()
        suggested.subList(0, i + 1).clear()
        return item
    }

    // "Add to queue": last in the user's queue.
    fun add(track: Track) {
        upNext.add(QueueItem(track))
    }

    // "Play next": first in the user's queue, ahead of anything already added.
    fun addNext(track: Track) {
        upNext.add(0, QueueItem(track))
    }

    // Moves a "Next from" song, or a suggestion (now the user's pick), into "In your queue".
    fun promote(id: String) {
        val i = remaining.indexOfFirst { it.id == id }
        if (i >= 0) {
            upNext.add(remaining.removeAt(i))
            return
        }
        val j = suggested.indexOfFirst { it.id == id }
        if (j >= 0) upNext.add(suggested.removeAt(j).copy(suggested = false))
    }

    fun removeQueued(id: String) {
        upNext.removeAll { it.id == id }
    }

    // "Move to top": first in "In your queue", from there, from "Next from" or from the suggestions.
    fun moveToTop(id: String) {
        upNext.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { upNext.add(0, upNext.removeAt(it)); return }
        remaining.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { upNext.add(0, remaining.removeAt(it)); return }
        suggested.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { upNext.add(0, suggested.removeAt(it).copy(suggested = false)) }
    }

    // "Remove from queue", from any of the lists.
    fun remove(id: String): Removed? {
        upNext.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let {
            return Removed(upNext.removeAt(it), Removed.Place.UP_NEXT, it)
        }
        remaining.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let {
            return Removed(remaining.removeAt(it), Removed.Place.REMAINING, it)
        }
        suggested.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let {
            return Removed(suggested.removeAt(it), Removed.Place.SUGGESTED, it)
        }
        return null
    }

    fun restore(removed: Removed) {
        when (removed.place) {
            Removed.Place.UP_NEXT -> upNext.add(minOf(removed.index, upNext.size), removed.item)
            Removed.Place.REMAINING -> remaining.add(minOf(removed.index, remaining.size), removed.item)
            // Not if autoplay's songs were dropped since.
            Removed.Place.SUGGESTED -> if (autoplay && !keepsGoing) {
                suggested.add(minOf(removed.index, suggested.size), removed.item)
            }
        }
    }

    // Drag to reorder in "In your queue": moves the song at `from` to `to` (both positions in
    // `upNext`, `to` counted after the song is taken out).
    fun moveQueued(from: Int, to: Int) {
        if (from !in upNext.indices) return
        val item = upNext.removeAt(from)
        upNext.add(to.coerceIn(0, upNext.size), item)
    }

    fun clearQueued() {
        upNext.clear()
    }

    // Song radio for the song that's on: its songs become the list to continue from. Autoplay's
    // songs, found for the old list, are dropped.
    fun continueWith(tracks: List<Track>, name: String) {
        contextName = name
        contextTracks = tracks
        remaining.replaceWith(tracks.map { QueueItem(it) })
        suggested.clear()
    }

    // Autoplay found songs like the one playing: they go last, after the user's songs and the rest
    // of the list. Songs already played (as far back as history goes), playing or queued are left
    // out. Nothing is added while autoplay is off or repeat keeps the queue going.
    fun addSuggestions(tracks: List<Track>) {
        if (!autoplay || keepsGoing) return
        val seen = (history + upNext + remaining + suggested).map { it.track.id }.toMutableSet()
        nowPlaying?.let { seen += it.track.id }
        for (track in tracks) {
            if (seen.add(track.id)) suggested.add(QueueItem(track, suggested = true))
        }
    }

    // Turning autoplay off drops its songs.
    fun setAutoplay(on: Boolean) {
        autoplay = on
        if (!on) suggested.clear()
    }

    // Off → all → one → off. Once repeat keeps the queue going, autoplay's songs would never play:
    // they're dropped.
    fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        if (keepsGoing) suggested.clear()
    }

    // Everything, forgotten (on log out).
    fun clear() {
        history.clear()
        nowPlaying = null
        upNext.clear()
        leaveList()
        suggested.clear()
        shuffle = false
        repeatMode = RepeatMode.OFF
        autoplay = true
    }

    // Autoplay has taken over: there's no list any more.
    private fun leaveList() {
        contextName = ""
        contextTracks = emptyList()
        remaining.clear()
    }

    private fun pushHistory() {
        val current = nowPlaying ?: return
        history.add(current)
        if (history.size > HISTORY_LIMIT) history.subList(0, history.size - HISTORY_LIMIT).clear()
    }

    private fun MutableList<QueueItem>.replaceWith(items: List<QueueItem>) {
        clear()
        addAll(items)
    }

    companion object {
        private const val HISTORY_LIMIT = 50
        private const val RESTART_AFTER_SEC = 3.0
    }
}
