package com.radioactive11.rezo.data.library

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.Notices
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.AddSongsResult
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.Track
import java.text.Collator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Your library (the iPhone app's LibraryStore.swift): your playlists and the ones you joined (Liked
// songs among them), and the artists you follow. Shared by every screen, so a rename, a delete or
// a new song shows everywhere. Pins are kept on this phone, per account. Every change shows at
// once, then syncs; a failure puts it back with "Couldn't update. Try again."
//
// The actions run in the app's own scope, so leaving a screen halfway through one doesn't stop it
// (or its undo when it fails).
class LibraryStore(
    private val api: RezoApi,
    private val notices: Notices,
    private val context: Application,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private var account: String? = null
    private val pendingRemovals = mutableMapOf<String, Job>()

    // MARK: - Loading

    // Whose pins to show (the signed-in account). AppGraph calls this when the account changes.
    fun use(account: String?) {
        if (account == this.account) return
        this.account = account
        _state.update { it.copy(pins = prefs.getStringSet(pinsKey, null).orEmpty().toSet()) }
    }

    // Loads (or reloads) the playlists and followed artists. A failed reload keeps what's showing.
    suspend fun load() = inApp {
        val lists = async { runCatchingApi { api.playlists() } }
        val followed = async { runCatchingApi { api.followedArtists() } }
        val playlists = lists.await()
        if (playlists != null) {
            _state.update { it.copy(playlists = playlists, phase = LibraryPhase.LOADED) }
        } else if (_state.value.phase != LibraryPhase.LOADED) {
            _state.update { it.copy(phase = LibraryPhase.FAILED) }
        }
        followed.await()?.let { artists -> _state.update { it.copy(artists = artists) } }
        loadAllMembers()
    }

    // Loads again in the background (after a change on a playlist's page).
    fun reload() {
        scope.launch { load() }
    }

    // The people in each shared playlist, for the faces on its tile.
    private suspend fun loadAllMembers() = coroutineScope {
        val shared = _state.value.playlists.filter { it.isShared && !it.isLiked }.map { it.id }
        shared.map { id -> async { id to runCatchingApi { api.playlistMembers(id) } } }.awaitAll()
            .forEach { (id, found) -> if (found != null) _state.update { it.copy(members = it.members + (id to found)) } }
    }

    // The people in one playlist (after someone joins or is taken out).
    suspend fun loadMembers(playlistId: String) = inApp {
        runCatchingApi { api.playlistMembers(playlistId) }?.let { found ->
            _state.update { it.copy(members = it.members + (playlistId to found)) }
        }
    }

    // Forgets everything (signed out).
    fun clear() {
        pendingRemovals.values.forEach { it.cancel() }
        pendingRemovals.clear()
        _state.value = LibraryState(pins = _state.value.pins)
    }

    // MARK: - What's showing

    // Everything, filtered and sorted: pinned first, then the sort. Artists have no dates, so for
    // Recents and Recently added they follow the playlists, newest follow first.
    fun items(state: LibraryState, filter: LibraryFilter?, sort: LibrarySort): List<LibraryItem> {
        val all = buildList {
            state.playlists.forEachIndexed { index, playlist ->
                if (playlist.id !in state.hidden) add(item(playlist, state, index))
            }
            state.artists.forEachIndexed { index, artist -> add(item(artist, state, index)) }
        }
        val shown = all.filter { item ->
            when (filter) {
                null -> true
                LibraryFilter.PLAYLISTS -> item.kind != LibraryItem.Kind.ARTIST
                LibraryFilter.SHARED -> item.playlist?.isShared == true
                LibraryFilter.ARTISTS -> item.kind == LibraryItem.Kind.ARTIST
            }
        }
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return shown.sortedWith { a, b ->
            if (a.pinned != b.pinned) return@sortedWith if (a.pinned) -1 else 1
            when (sort) {
                LibrarySort.RECENTS, LibrarySort.ADDED -> {
                    val aArtist = a.kind == LibraryItem.Kind.ARTIST
                    val bArtist = b.kind == LibraryItem.Kind.ARTIST
                    if (aArtist != bArtist) return@sortedWith if (bArtist) -1 else 1
                    val pa = a.playlist
                    val pb = b.playlist
                    if (pa != null && pb != null) {
                        val da = if (sort == LibrarySort.RECENTS) pa.updated else pa.created
                        val db = if (sort == LibrarySort.RECENTS) pb.updated else pb.created
                        if (da != db) return@sortedWith db.compareTo(da)
                    }
                    a.order.compareTo(b.order)
                }
                LibrarySort.ALPHABETICAL -> collator.compare(a.name, b.name)
                LibrarySort.CREATOR -> collator.compare(a.creator, b.creator).takeIf { it != 0 }
                    ?: collator.compare(a.name, b.name)
            }
        }
    }

    // "You", else their name, else "Someone".
    fun personName(person: PlaylistPerson): String =
        person.displayName(context.getString(R.string.engine_person_you), context.getString(R.string.engine_person_someone))

    private fun item(playlist: Playlist, state: LibraryState, order: Int): LibraryItem = LibraryItem(
        id = LibraryItem.id(playlist),
        kind = if (playlist.isLiked) LibraryItem.Kind.LIKED else LibraryItem.Kind.PLAYLIST,
        name = if (playlist.isLiked) context.getString(R.string.engine_liked_songs) else playlist.title,
        covers = playlist.coverImages,
        playlist = playlist,
        artist = null,
        people = if (playlist.isShared) state.members[playlist.id]?.everyone ?: listOf(playlist.owner) else emptyList(),
        pinned = LibraryItem.id(playlist) in state.pins,
        order = order,
        creator = if (playlist.isLiked) context.getString(R.string.engine_person_you) else personName(playlist.owner),
    )

    private fun item(artist: Artist, state: LibraryState, order: Int): LibraryItem = LibraryItem(
        id = LibraryItem.id(artist),
        kind = LibraryItem.Kind.ARTIST,
        name = artist.title,
        covers = listOfNotNull(artist.image?.ifEmpty { null }),
        playlist = null,
        artist = artist,
        people = emptyList(),
        pinned = LibraryItem.id(artist) in state.pins,
        order = order,
        creator = artist.title,
    )

    // MARK: - Artists

    // Follows the artist (from a menu). The server has no way to unfollow yet.
    suspend fun follow(artist: Artist) = inApp {
        if (_state.value.isFollowing(artist.amId)) return@inApp
        _state.update { it.copy(artists = listOf(artist) + it.artists) }
        try {
            val result = api.followArtists(listOf(artist))
            if (result.followed.orEmpty().any { it.amId == artist.amId }) {
                notices.show(context.getString(R.string.engine_following, artist.title), seconds = 2.6)
                return@inApp
            }
            notices.show(context.getString(R.string.engine_follow_failed, artist.title))
        } catch (_: ApiError) {
            notices.show(context.getString(R.string.engine_update_failed))
        }
        _state.update { state -> state.copy(artists = state.artists.filter { it.amId != artist.amId }) }
    }

    // The artist page followed someone itself: they show in the library straight away.
    fun followed(artist: Artist) {
        if (_state.value.isFollowing(artist.amId)) return
        _state.update { it.copy(artists = listOf(artist) + it.artists) }
    }

    // MARK: - Pins

    // `id`: a LibraryItem's id ("playlist:…", "artist:…").
    fun togglePin(id: String) {
        val pinned = id in _state.value.pins
        _state.update { it.copy(pins = if (pinned) it.pins - id else it.pins + id) }
        notices.show(context.getString(if (pinned) R.string.engine_unpinned else R.string.engine_pinned), seconds = 3.2)
        prefs.edit { putStringSet(pinsKey, _state.value.pins) }
    }

    private val pinsKey: String get() = "library.pins.${account ?: "signed-out"}"

    // MARK: - Playlists

    // A new playlist, at the top (after Liked songs). Collaborative ones get their invite link
    // straight away.
    suspend fun create(title: String, collaborative: Boolean): Playlist? = inApp {
        var playlist = try {
            api.createPlaylist(title)
        } catch (e: ApiError) {
            notices.show(errorMessage(e, context.getString(R.string.engine_create_failed)))
            return@inApp null
        }
        _state.update { state ->
            val at = state.playlists.indexOfFirst { it.isLiked }.let { if (it >= 0) it + 1 else 0 }
            state.copy(playlists = state.playlists.toMutableList().apply { add(at, playlist) })
        }
        if (collaborative) {
            turnOnInvite(playlist)?.let { code -> playlist = playlist.copy(inviteCode = code) }
        }
        notices.show(context.getString(R.string.engine_created, title), seconds = 3.2)
        playlist
    }

    // A playlist's new details, from its page.
    fun update(playlist: Playlist) = change(playlist.id) { playlist }

    // Saves the edit panel's name (up to 100 characters) and description (up to 300). Only what
    // changed is sent. Shows at once; a failure puts it back. Gives back the saved playlist, or
    // null when nothing changed or it failed.
    suspend fun saveDetails(playlist: Playlist, title: String, description: String): Playlist? = inApp {
        if (!playlist.isMine || playlist.isLiked) return@inApp null
        val newTitle = title.trim().take(100).takeIf { it.isNotEmpty() && it != playlist.title }
        val newDescription = description.trim().take(300).takeIf { it != (playlist.description ?: "") }
        if (newTitle == null && newDescription == null) return@inApp null

        update(playlist.copy(title = newTitle ?: playlist.title, description = newDescription ?: playlist.description))
        try {
            api.updatePlaylist(playlist.id, newTitle, newDescription).also { update(it) }
        } catch (_: ApiError) {
            update(playlist)
            notices.show(context.getString(R.string.engine_update_failed))
            null
        }
    }

    // Deletes your playlist, or leaves someone else's. It goes at once, with Undo; the server hears
    // about it only once the notice closes (4 seconds).
    fun remove(playlist: Playlist) {
        val id = playlist.id
        _state.update { it.copy(hidden = it.hidden + id) }
        pendingRemovals[id]?.cancel()
        pendingRemovals[id] = scope.launch {
            delay(4000)
            pendingRemovals.remove(id)
            try {
                if (playlist.isMine) api.deletePlaylist(id) else api.leavePlaylist(id)
                _state.update { state ->
                    state.copy(playlists = state.playlists.filter { it.id != id }, members = state.members - id)
                }
            } catch (_: ApiError) {
                notices.show(context.getString(R.string.engine_update_failed))
            }
            _state.update { it.copy(hidden = it.hidden - id) }
        }
        val words = if (playlist.isMine) R.string.engine_deleted else R.string.engine_left
        notices.show(context.getString(words, playlist.title), seconds = 4.0) {
            pendingRemovals.remove(id)?.cancel()
            _state.update { it.copy(hidden = it.hidden - id) }
        }
    }

    // Turns the invite link on (anyone with it can join and add songs) and gives its code. A link
    // that's already on stays the same.
    suspend fun turnOnInvite(playlist: Playlist): String? = inApp {
        _state.value.playlist(playlist.id)?.inviteCode ?: playlist.inviteCode ?: newInvite(playlist.id)
    }

    // Turns the invite link on, from the playlist's menu.
    suspend fun makeCollaborative(playlist: Playlist) = inApp {
        if (turnOnInvite(playlist) != null) {
            notices.show(context.getString(R.string.engine_now_collaborative, playlist.title), seconds = 3.2)
        }
    }

    // A new invite link; the old one stops working.
    suspend fun resetInvite(playlist: Playlist) = inApp {
        if (newInvite(playlist.id) != null) notices.show(context.getString(R.string.engine_new_link), seconds = 3.2)
    }

    private suspend fun newInvite(id: String): String? = try {
        val code = api.createInvite(id).inviteCode
        change(id) { it.copy(inviteCode = code) }
        code
    } catch (_: ApiError) {
        notices.show(context.getString(R.string.engine_update_failed))
        null
    }

    // Turns the invite link off: nobody new can join, and the people already in it stay.
    suspend fun turnOffInvite(playlist: Playlist) = inApp {
        val before = _state.value.playlist(playlist.id)?.inviteCode
        change(playlist.id) { it.copy(inviteCode = null) }
        notices.show(context.getString(R.string.engine_link_off), seconds = 3.2)
        try {
            api.deleteInvite(playlist.id)
        } catch (_: ApiError) {
            change(playlist.id) { it.copy(inviteCode = before) }
            notices.show(context.getString(R.string.engine_update_failed))
        }
    }

    // Takes someone out of your playlist. The songs they added stay.
    suspend fun removeMember(person: PlaylistPerson, playlist: Playlist) = inApp {
        val before = _state.value.members[playlist.id]
        if (before != null) {
            val after = before.copy(members = before.members.filter { it.id != person.id })
            _state.update { it.copy(members = it.members + (playlist.id to after)) }
        }
        change(playlist.id) { it.copy(memberCount = maxOf(it.memberCount - 1, 0)) }
        notices.show(context.getString(R.string.engine_member_removed, personName(person)), seconds = 3.2)
        try {
            api.removeMember(playlist.id, person.id)
        } catch (_: ApiError) {
            if (before != null) _state.update { it.copy(members = it.members + (playlist.id to before)) }
            change(playlist.id) { it.copy(memberCount = it.memberCount + 1) }
            notices.show(context.getString(R.string.engine_update_failed))
        }
    }

    // MARK: - Songs in playlists

    // "Add to playlist": adds songs to one of your playlists and says how it went ("Added to Late
    // nights", "Added 12 songs to Late nights", "Already in Late nights"). False if it didn't
    // reach the server.
    suspend fun addToPlaylist(tracks: List<Track>, playlist: Playlist): Boolean = inApp {
        if (tracks.isEmpty()) return@inApp false
        val result = try {
            api.addPlaylistSongs(playlist.id, tracks.map { it.id })
        } catch (e: ApiError) {
            notices.show(errorMessage(e, context.getString(R.string.engine_update_failed)))
            return@inApp false
        }
        val added = result.added?.size ?: 0
        val already = result.skipped.orEmpty().count { it.reason == "already_added" }
        when {
            added > 1 -> notices.show(context.resources.getQuantityString(R.plurals.engine_added_many_to, added, added, playlist.title), seconds = 2.6)
            added == 1 -> notices.show(context.getString(R.string.engine_added_to, playlist.title), seconds = 2.6)
            already > 0 -> notices.show(context.getString(R.string.engine_already_in, playlist.title))
            tracks.size == 1 -> notices.show(context.getString(R.string.engine_cant_add_song, tracks[0].title))
            else -> notices.show(context.getString(R.string.engine_cant_add_songs))
        }
        reload()
        true
    }

    // Which of your playlists have this song in them, by playlist id (the Add to playlist sheet's
    // ticks). Empty if it couldn't be found out.
    suspend fun playlistsContaining(trackId: String): Map<String, Boolean> =
        runCatchingApi { api.playlists(containsAmId = trackId) }.orEmpty().associate { it.id to (it.containsTrack ?: false) }

    // A playlist page's own edits. Each throws ApiError for the page to put its list back, and
    // reloads the library when it worked (song counts and covers change).

    // Adds songs to the end of the playlist.
    suspend fun addSongs(playlistId: String, amIds: List<String>): AddSongsResult = inApp {
        api.addPlaylistSongs(playlistId, amIds).also { reload() }
    }

    // Takes a song out of the playlist.
    suspend fun removeSong(playlistId: String, amId: String) = inApp {
        api.removePlaylistSong(playlistId, amId)
        reload()
    }

    // Puts a song after `afterAmId` (null: at the top).
    suspend fun moveSong(playlistId: String, amId: String, afterAmId: String?) = inApp {
        api.movePlaylistSong(playlistId, amId, afterAmId)
        reload()
    }

    // MARK: - Helpers

    private fun change(id: String, edit: (Playlist) -> Playlist) {
        _state.update { state -> state.copy(playlists = state.playlists.map { if (it.id == id) edit(it) else it }) }
    }

    // Runs `block` in the app's scope (on the main thread) and waits for it.
    private suspend fun <T> inApp(block: suspend CoroutineScope.() -> T): T = scope.async(block = block).await()

    private suspend fun <T> runCatchingApi(block: suspend () -> T): T? = try {
        block()
    } catch (_: ApiError) {
        null
    }

    // The server's reason when it's one people can act on (a full playlist), else `fallback`.
    fun errorMessage(error: ApiError, fallback: String): String =
        if (error.status == 409) context.getString(R.string.engine_playlist_limit) else fallback
}
