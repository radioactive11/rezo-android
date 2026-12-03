package com.radioactive11.rezo.ui.library

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistMembers
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.PlaylistSong
import com.radioactive11.rezo.data.model.SongResult
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.toTrack
import java.text.Collator
import java.text.Normalizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

enum class PlaylistPhase {
    LOADING,
    LOADED,

    // Not there, or not yours to see (the server says 404 for both).
    MISSING,
    FAILED,
}

// The playlist page's sorts. Liked songs has no custom order (it's newest first).
enum class PlaylistSort(@StringRes val label: Int) {
    CUSTOM(R.string.playlist_sort_custom),
    RECENT(R.string.playlist_sort_recent),
    TITLE(R.string.playlist_sort_title),
    ARTIST(R.string.playlist_sort_artist),
}

// Edit mode's fields, saved together with Done.
data class PlaylistDraft(val title: String = "", val description: String = "", val inviteLink: Boolean = false)

// Search songs to add (from an empty playlist).
data class AddSongsState(val query: String = "", val results: List<SongResult> = emptyList(), val searching: Boolean = false)

// Everything a playlist's page shows at one moment.
data class PlaylistUiState(
    val phase: PlaylistPhase = PlaylistPhase.LOADING,
    // "Liked songs", the playlist's title, or (until it loads) the name it was opened with.
    val title: String = "",
    val playlist: Playlist? = null,
    val members: PlaylistMembers? = null,
    // In the playlist's own order (Liked songs: newest first).
    val songs: List<PlaylistSong> = emptyList(),
    val songsLoaded: Boolean = false,
    val query: String = "",
    val sort: PlaylistSort = PlaylistSort.CUSTOM,
    // The songs as they show: searched, then sorted. Play plays this.
    val view: List<PlaylistSong> = emptyList(),
    // Recommended songs; the first four show.
    val suggestions: List<Track> = emptyList(),
    val loadingSuggestions: Boolean = false,
    val refreshing: Boolean = false,
    val editing: Boolean = false,
    val draft: PlaylistDraft = PlaylistDraft(),
) {
    val isLiked: Boolean get() = playlist?.isLiked == true
    val isMine: Boolean get() = playlist?.isMine == true
    val isShared: Boolean get() = playlist?.isShared == true

    // Owners and members can add, remove and reorder songs; Liked songs can't be reordered.
    val canReorder: Boolean get() = !isLiked

    // Dragging works only in the playlist's own order, with no search.
    val canDrag: Boolean get() = canReorder && sort == PlaylistSort.CUSTOM && query.isEmpty()
    val sorts: List<PlaylistSort>
        get() = if (isLiked) listOf(PlaylistSort.RECENT, PlaylistSort.TITLE, PlaylistSort.ARTIST) else PlaylistSort.entries
    val defaultSort: PlaylistSort get() = if (isLiked) PlaylistSort.RECENT else PlaylistSort.CUSTOM

    // The owner, then everyone who joined; just the owner when it isn't shared.
    val people: List<PlaylistPerson>
        get() = playlist?.let { if (it.isShared) members?.everyone ?: listOf(it.owner) else listOf(it.owner) }.orEmpty()

    // The first four covers in the playlist's order.
    val covers: List<String> get() = if (songsLoaded) songs.take(4).map { it.image } else playlist?.coverImages.orEmpty()
    val songCount: Int get() = if (songsLoaded) songs.size else playlist?.trackCount ?: 0
    val totalMillis: Long get() = songs.sumOf { (it.durationMs ?: 0).toLong() }

    // Loaded, and no songs at all (not just none matching the search).
    val isEmpty: Boolean get() = songsLoaded && songs.isEmpty()
}

/**
 * A playlist's page (the iPhone app's PlaylistModel), Liked songs too: the playlist, the people in
 * it, every song, and songs to suggest. Search and sort make the view; Play plays the view. Every
 * change shows at once and syncs through AppGraph.library; a failure puts it back.
 */
class PlaylistViewModel(
    private val app: Application,
    private val id: String,
    name: String?,
    startEditing: Boolean,
) : AndroidViewModel(app) {
    private val api = AppGraph.api
    private val library = AppGraph.library
    private val likes = AppGraph.likes
    private val notices = AppGraph.notices
    private val prefs = app.getSharedPreferences("library_ui", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(PlaylistUiState(title = name.orEmpty()))
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    private val _addSongs = MutableStateFlow(AddSongsState())
    val addSongs: StateFlow<AddSongsState> = _addSongs.asStateFlow()

    // Opened with Edit playlist (or just made): edit mode starts once it's loaded.
    private var editWhenLoaded = startEditing

    // Songs already suggested, so a refresh brings new ones; and the songs to find them from.
    private val suggested = mutableSetOf<String>()
    private val seeds = ArrayDeque<String>()

    // Removals still on their way to the server, so an Undo waits for them.
    private val removals = mutableMapOf<String, Job>()

    // The list before a drag started, to put back if the move fails.
    private var beforeDrag: List<PlaylistSong>? = null
    private var searchJob: Job? = null

    private val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }

    init {
        // The library's copy changes when this page saves (a rename) or the invite link turns on or
        // off: use it here too.
        viewModelScope.launch {
            library.state.map { it.playlist(id) }.distinctUntilChanged().collect { known ->
                if (known != null && _state.value.phase != PlaylistPhase.MISSING) update { copy(playlist = known) }
            }
        }
        load()
    }

    // MARK: - Loading

    fun load() {
        viewModelScope.launch { loadNow() }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        update { copy(refreshing = true) }
        viewModelScope.launch {
            try {
                loadNow()
            } finally {
                update { copy(refreshing = false) }
            }
        }
    }

    private suspend fun loadNow() = coroutineScope {
        if (_state.value.phase == PlaylistPhase.FAILED) update { copy(phase = PlaylistPhase.LOADING) }
        useSavedSort()
        val found = async { attempt { api.playlist(id) } }
        val list = async { runCatchingApi { api.allPlaylistSongs(id) } }

        val result = found.await()
        val loaded = result.getOrNull()
        val status = (result.exceptionOrNull() as? ApiError)?.status
        when {
            loaded != null -> {
                update { copy(playlist = loaded, phase = PlaylistPhase.LOADED) }
                library.update(loaded)
                useSavedSort()
            }
            status == 404 || status == 400 -> {
                list.cancel()
                update { copy(phase = PlaylistPhase.MISSING) }
                return@coroutineScope
            }
            _state.value.playlist == null -> {
                list.cancel()
                update { copy(phase = PlaylistPhase.FAILED) }
                return@coroutineScope
            }
            // A failed reload keeps what's showing.
            else -> update { copy(phase = PlaylistPhase.LOADED) }
        }

        val songs = list.await()
        if (songs != null) {
            update { copy(songs = songs, songsLoaded = true) }
        } else if (!_state.value.songsLoaded) {
            notices.show(app.getString(R.string.playlist_songs_failed))
        }

        val now = _state.value
        if (now.isShared) runCatchingApi { api.playlistMembers(id) }?.let { update { copy(members = it) } }
        if (now.isLiked) likes.markLiked(now.songs.map { it.amId }) else likes.load(now.songs.map { it.amId })

        if (editWhenLoaded) {
            editWhenLoaded = false
            if (now.isMine && !now.isLiked) startEditing()
        }
        if (_state.value.suggestions.isEmpty() && !now.isLiked) topUpSuggestions()
    }

    // MARK: - Search and sort

    fun setQuery(query: String) = update { copy(query = query) }

    fun setSort(sort: PlaylistSort) {
        update { copy(sort = sort) }
        prefs.edit { putString(sortKey, sort.name) }
    }

    // Saved per account and playlist, like rezo-web.
    private val sortKey: String get() = "playlist.sort.${AppGraph.auth.user.value?.id ?: "signed-out"}.$id"

    private fun useSavedSort() {
        val now = _state.value
        val saved = prefs.getString(sortKey, null)?.let { name -> PlaylistSort.entries.firstOrNull { it.name == name } }
        val chosen = saved?.takeIf { it in now.sorts } ?: now.defaultSort
        if (now.sort != chosen) update { copy(sort = chosen) }
    }

    // MARK: - Changes

    // Takes the song out at once, with Undo. In Liked songs it unlikes it.
    fun remove(song: PlaylistSong) {
        val now = _state.value
        val index = now.songs.indexOfFirst { it.amId == song.amId }
        if (index < 0) return
        val before = now.songs
        val afterId = if (index > 0) before[index - 1].amId else null
        val liked = now.isLiked
        update { copy(songs = songs.filter { it.amId != song.amId }) }
        removals[song.amId] = viewModelScope.launch {
            try {
                if (liked) {
                    if (!likes.set(song.track, false)) throw ApiError(0, "")
                } else {
                    library.removeSong(id, song.amId)
                }
            } catch (_: ApiError) {
                update { copy(songs = before) }
                notices.show(app.getString(R.string.playlist_remove_failed, song.name))
            }
            removals.remove(song.amId)
        }
        // The Undo runs in the app's scope, so it still works after leaving the page.
        notices.show(app.getString(R.string.playlist_removed, song.name), seconds = 2.6) {
            AppGraph.scope.launch { restore(song, afterId, before, liked) }
        }
    }

    // Undo: puts the song back where it was (Liked songs: likes it again, at the top).
    private suspend fun restore(song: PlaylistSong, afterId: String?, before: List<PlaylistSong>, liked: Boolean) {
        removals[song.amId]?.join()
        update { copy(songs = before) }
        try {
            if (liked) {
                if (!likes.set(song.track, true)) throw ApiError(0, "")
            } else {
                library.addSongs(id, listOf(song.amId))
                library.moveSong(id, song.amId, afterId)
            }
        } catch (_: ApiError) {
            notices.show(app.getString(R.string.playlist_restore_failed, song.name))
            runCatchingApi { api.allPlaylistSongs(id) }?.let { update { copy(songs = it, songsLoaded = true) } }
        }
    }

    // A drag in edit mode: the rows swap as the finger moves, and the server hears once it's let go.
    fun dragStarted() {
        beforeDrag = _state.value.songs
    }

    fun dragMove(from: Int, to: Int) {
        val songs = _state.value.songs
        if (from !in songs.indices || to !in songs.indices || from == to) return
        update { copy(songs = songs.toMutableList().apply { add(to, removeAt(from)) }) }
    }

    fun dragEnded(amId: String) {
        val before = beforeDrag ?: return
        beforeDrag = null
        val songs = _state.value.songs
        if (songs.map { it.amId } == before.map { it.amId }) return
        val index = songs.indexOfFirst { it.amId == amId }
        if (index < 0) return
        // The server puts it after the song now above it.
        val afterId = if (index > 0) songs[index - 1].amId else null
        viewModelScope.launch {
            try {
                library.moveSong(id, amId, afterId)
            } catch (_: ApiError) {
                update { copy(songs = before) }
                notices.show(app.getString(R.string.playlist_move_failed, songs[index].name))
            }
        }
    }

    // Move up / Move down, for TalkBack (which can't drag).
    fun moveBy(song: PlaylistSong, delta: Int) {
        val from = _state.value.songs.indexOfFirst { it.amId == song.amId }
        if (from < 0) return
        dragStarted()
        dragMove(from, from + delta)
        dragEnded(song.amId)
    }

    // Adds a song to the end of this playlist (a suggestion, or from search).
    fun add(track: Track) {
        val now = _state.value
        if (now.songs.any { it.amId == track.id }) {
            notices.show(app.getString(R.string.engine_already_in, now.title))
            return
        }
        update {
            copy(songs = songs + PlaylistSong.placeholder(track), suggestions = suggestions.filter { it.id != track.id })
        }
        notices.show(app.getString(R.string.engine_added_to, now.title), seconds = 2.6)
        viewModelScope.launch {
            try {
                val result = library.addSongs(id, listOf(track.id))
                val added = result.added?.firstOrNull()
                if (added != null) {
                    update { copy(songs = songs.map { if (it.amId == added.amId) added else it }) }
                } else if (result.skipped?.firstOrNull()?.reason == "not_found") {
                    update { copy(songs = songs.filter { it.amId != track.id }) }
                    notices.show(app.getString(R.string.engine_cant_add_song, track.title))
                }
                if (_state.value.suggestions.size < 4) topUpSuggestions()
            } catch (e: ApiError) {
                update { copy(songs = songs.filter { it.amId != track.id }) }
                notices.show(library.errorMessage(e, app.getString(R.string.engine_update_failed)))
            }
        }
    }

    // MARK: - Edit mode

    fun startEditing() {
        val playlist = _state.value.playlist ?: return
        if (playlist.isLiked) return
        update {
            copy(
                editing = true,
                query = "",
                draft = PlaylistDraft(playlist.title, playlist.description.orEmpty(), playlist.inviteCode != null),
            )
        }
    }

    fun editDraft(draft: PlaylistDraft) = update { copy(draft = draft) }

    // Done: saves everything at once. It shows straight away and syncs in the background.
    fun finishEditing() {
        val now = _state.value
        update { copy(editing = false) }
        val playlist = now.playlist ?: return
        if (!playlist.isMine) return
        val draft = now.draft
        viewModelScope.launch {
            library.saveDetails(playlist, draft.title, draft.description)
            if (draft.inviteLink != (playlist.inviteCode != null)) {
                val current = library.state.value.playlist(id) ?: playlist
                if (draft.inviteLink) library.makeCollaborative(current) else library.turnOffInvite(current)
            }
        }
    }

    // MARK: - Recommended

    // Drops the three at the top and finds more.
    fun refreshSuggestions() {
        update { copy(suggestions = suggestions.drop(3)) }
        viewModelScope.launch { topUpSuggestions() }
    }

    // The next few: songs like ones in the playlist, or, for an empty playlist, the charts.
    private suspend fun topUpSuggestions() {
        if (_state.value.loadingSuggestions) return
        update { copy(loadingSuggestions = true) }
        try {
            val songs = _state.value.songs
            val inPlaylist = songs.map { it.amId }.toSet()
            var attempts = 0
            while (_state.value.suggestions.size < 7 && attempts < 3) {
                attempts++
                val found: List<Track> = if (songs.isEmpty()) {
                    runCatchingApi { api.trending() }?.songs.orEmpty().map { it.toTrack() }
                } else {
                    if (seeds.isEmpty()) seeds.addAll(songs.map { it.amId }.shuffled())
                    val seed = seeds.removeFirst()
                    runCatchingApi { api.similarSongs(seed, (suggested + inPlaylist).take(60)) }.orEmpty()
                }
                val fresh = found.filter { it.id !in inPlaylist && suggested.add(it.id) }
                update { copy(suggestions = suggestions + fresh) }
                if (songs.isEmpty()) break
            }
        } finally {
            update { copy(loadingSuggestions = false) }
        }
    }

    // MARK: - Search songs to add

    fun searchToAdd(query: String) {
        _addSongs.value = _addSongs.value.copy(query = query)
        searchJob?.cancel()
        val text = query.trim()
        if (text.isEmpty()) {
            _addSongs.value = AddSongsState(query = query)
            return
        }
        searchJob = viewModelScope.launch {
            // Waits for a pause in typing.
            delay(300)
            _addSongs.value = _addSongs.value.copy(searching = true)
            val found = runCatchingApi { api.searchSongs(text) }.orEmpty()
            _addSongs.value = _addSongs.value.copy(results = found, searching = false)
        }
    }

    fun clearSearchToAdd() {
        searchJob?.cancel()
        _addSongs.value = AddSongsState()
    }

    // MARK: - Helpers

    // Applies [change], then works out the view and the title again.
    private fun update(change: PlaylistUiState.() -> PlaylistUiState) {
        val before = _state.value
        var next = before.change()
        if (next.songs != before.songs || next.query != before.query || next.sort != before.sort || before.view.isEmpty() && next.songs.isNotEmpty()) {
            next = next.copy(view = view(next.songs, next.query, next.sort))
        }
        val title = next.playlist?.let { if (it.isLiked) app.getString(R.string.engine_liked_songs) else it.title } ?: next.title
        if (title != next.title) next = next.copy(title = title)
        _state.value = next
    }

    private fun view(songs: List<PlaylistSong>, query: String, sort: PlaylistSort): List<PlaylistSong> {
        val text = fold(query.trim())
        val found = if (text.isEmpty()) songs else songs.filter { fold(it.name).contains(text) || fold(it.artistName).contains(text) }
        return when (sort) {
            PlaylistSort.CUSTOM -> found
            PlaylistSort.RECENT -> found.map { it to it.added }.sortedByDescending { it.second }.map { it.first }
            PlaylistSort.TITLE -> found.sortedWith { a, b -> collator.compare(a.name, b.name) }
            PlaylistSort.ARTIST -> found.sortedWith { a, b ->
                collator.compare(a.artistName, b.artistName).takeIf { it != 0 } ?: collator.compare(a.name, b.name)
            }
        }
    }

    // Lower case without accents, so "beyonce" finds "Beyoncé".
    private fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Accents, "").lowercase()

    private suspend fun <T> runCatchingApi(block: suspend () -> T): T? = try {
        block()
    } catch (_: ApiError) {
        null
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: ApiError) {
        Result.failure(e)
    }

    private companion object {
        val Accents = Regex("\\p{Mn}+")
    }
}
