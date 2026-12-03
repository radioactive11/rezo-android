package com.radioactive11.rezo.player

import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Autoplay (rezo-web's lib/player/autoplay.ts, the iPhone app's Autoplay.swift): the music keeps
// going with songs similar to the one playing (GET /api/v1/tracks/similar). As soon as the queue
// is nearly out (2 or fewer songs after the current one), it asks, and the songs that come back go
// straight into the queue, after the user's songs and the rest of the list. The first ask about a
// song can take ~20 s while the server builds its list (and may come back short, even empty), so
// asking this early hides the wait. Used on the main thread only.
internal class SimilarSongs(private val api: RezoApi, private val scope: CoroutineScope) {
    // Songs came back: add them to the queue.
    var onFound: (List<Track>) -> Unit = {}

    // A request started (true) or ended (false).
    var onFinding: (Boolean) -> Unit = {}

    // The one request in flight: the song it's about, and its number (each ask gets the next one).
    private class Pending(val seed: String, val number: Int, val job: Job)

    private var pending: Pending? = null
    private var asks = 0

    // The queue place it last asked about, so it asks once per song, not on every queue change.
    private var askedFor: String? = null

    // Songs whose answer came back empty or failed, and how many times.
    private val misses = LinkedHashMap<String, Int>()

    // The queue changed (a new song, a song removed…): if it's nearly out, ask about the song
    // playing, once per song.
    fun prefetch(queue: PlayQueue) {
        val now = queue.nowPlaying ?: return
        if (!queue.autoplay || queue.keepsGoing || queue.songsLeft > ASK_WHEN_LEFT || askedFor == now.id) return
        askedFor = now.id
        ask(now.track.id, excluded(queue))
    }

    // The queue ran out with no suggestions in it: waits for the request in flight, else asks about
    // the last song (its one retry, if it came back empty before). Whatever it finds is added before
    // this returns.
    suspend fun fill(queue: PlayQueue) {
        val last = queue.nowPlaying ?: return
        if (!queue.autoplay) return
        val job = pending?.job ?: ask(last.track.id, excluded(queue))
        job?.join()
    }

    // Stop and forget (a new list, autoplay turned off, repeat turned on, sign out).
    fun reset() {
        pending?.job?.cancel()
        pending = null
        askedFor = null
        misses.clear()
        onFinding(false)
    }

    // One request at a time: asking about the song already in flight gives back that request;
    // asking about another drops the old one (the server finishes building that song's list
    // anyway). Null when this song has had all its asks.
    private fun ask(seed: String, exclude: List<String>): Job? {
        pending?.let { if (it.seed == seed) return it.job }
        if ((misses[seed] ?: 0) >= MAX_ASKS) return null
        pending?.job?.cancel()

        asks += 1
        val number = asks
        // Started only once it's `pending`, so even an answer that comes back at once finds itself.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val songs = api.similarSongs(seed, exclude)
                if (songs.isEmpty()) {
                    miss(seed)
                } else {
                    misses.remove(seed)
                    onFound(songs)
                }
            } catch (e: ApiError) {
                // An unknown song (404) won't become known: don't ask about it again.
                miss(seed, if (e.status == 404) MAX_ASKS else 1)
            } finally {
                // Dropped for another song (or a reset) leaves `pending` to the newer one.
                if (pending?.number == number) {
                    pending = null
                    onFinding(false)
                }
            }
        }
        pending = Pending(seed, number, job)
        onFinding(true)
        job.start()
        return job
    }

    private fun miss(seed: String, times: Int = 1) {
        misses[seed] = (misses[seed] ?: 0) + times
        if (misses.size > MISSES_KEPT) misses.keys.firstOrNull { it != seed }?.let { misses.remove(it) }
    }

    // Apple ids the answer should leave out: songs still queued (suggestions included), then the
    // last ~20 played.
    private fun excluded(queue: PlayQueue): List<String> {
        val items = queue.upNext + queue.remaining + queue.suggested + queue.history.takeLast(RECENT_EXCLUDED).reversed()
        return items.map { it.track.id }.distinct().take(MAX_EXCLUDED)
    }

    private companion object {
        // Ask once the queue has this many songs (or fewer) after the current one.
        const val ASK_WHEN_LEFT = 2

        // The answer leaves out what's queued and this many songs played lately; at most this many.
        const val RECENT_EXCLUDED = 20
        const val MAX_EXCLUDED = 50

        // A song whose answer comes back empty (or fails) gets one more ask, when the queue runs
        // out. After that it isn't asked about again until the user starts a new list.
        const val MAX_ASKS = 2

        // Songs remembered as having come back empty.
        const val MISSES_KEPT = 200
    }
}
