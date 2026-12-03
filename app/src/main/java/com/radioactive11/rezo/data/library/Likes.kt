package com.radioactive11.rezo.data.library

import android.app.Application
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.Notices
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Which songs you've liked, shared by every screen that shows a heart (the iPhone app's
// Likes.swift). Looked up from the server as songs appear (GET /api/v1/likes/status, 100 at a
// time). Liking shows at once and syncs; a failure puts it back.
class Likes(
    private val api: RezoApi,
    private val notices: Notices,
    private val context: Application,
    private val scope: CoroutineScope,
) {
    private val _liked = MutableStateFlow<Set<String>>(emptySet())

    // The ids of the songs known to be liked. Screens read `isLiked` against this.
    val liked: StateFlow<Set<String>> = _liked.asStateFlow()

    // Songs whose status is known.
    private val known = mutableSetOf<String>()

    // Called after a like or unlike reaches the server (Library's song count changes).
    var onChange: () -> Unit = {}

    fun isLiked(id: String): Boolean = id in _liked.value

    // Finds out about any of `ids` not looked up yet.
    suspend fun load(ids: Collection<String>) = withContext(Dispatchers.Main.immediate) {
        val unknown = ids.toSet() - known
        for (batch in unknown.chunked(100)) {
            val status = try {
                api.likeStatus(batch)
            } catch (_: ApiError) {
                continue
            }
            known += status.keys
            _liked.update { liked -> liked + status.filterValues { it }.keys - status.filterValues { !it }.keys }
        }
    }

    // Songs a long-press menu may ask about, looked up together a moment after they show, so each
    // menu's heart is right.
    private val wanted = mutableSetOf<String>()
    private var wantJob: Job? = null

    fun want(id: String) {
        if (id in known || !wanted.add(id)) return
        wantJob?.cancel()
        wantJob = scope.launch {
            delay(400)
            val ids = wanted.toList()
            wanted.clear()
            load(ids)
        }
    }

    // Songs known to be liked (they're in Liked songs).
    fun markLiked(ids: Collection<String>) {
        known += ids
        _liked.update { it + ids }
    }

    // Likes or unlikes the song. Returns false if the server said no (and it's been put back).
    suspend fun set(track: Track, liked: Boolean): Boolean = scope.async {
        val id = track.id
        val before = id in _liked.value
        if (before == liked) return@async true
        known += id
        _liked.update { if (liked) it + id else it - id }
        try {
            if (liked) api.like(id) else api.unlike(id)
            onChange()
            true
        } catch (_: ApiError) {
            _liked.update { if (before) it + id else it - id }
            notices.show(context.getString(R.string.engine_update_failed))
            false
        }
    }.await()

    // The heart button.
    suspend fun toggle(track: Track): Boolean = set(track, !isLiked(track.id))

    // Forgets everything (another account signed in, or signed out).
    fun clear() {
        wantJob?.cancel()
        wanted.clear()
        known.clear()
        _liked.value = emptySet()
    }
}
