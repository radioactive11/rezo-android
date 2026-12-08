package com.radioactive11.rezo.ui.menus

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.catalog.Catalog.SongSource
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.SleepTimer
import com.radioactive11.rezo.ui.artist.shareLink
import com.radioactive11.rezo.ui.library.AddToPlaylistSheet
import com.radioactive11.rezo.ui.library.DeletePlaylistDialog
import com.radioactive11.rezo.ui.library.InviteSheetHost
import com.radioactive11.rezo.ui.library.NewPlaylistSheet
import com.radioactive11.rezo.ui.library.RezoSheet
import com.radioactive11.rezo.ui.library.SheetAction
import com.radioactive11.rezo.ui.library.SheetRow
import com.radioactive11.rezo.ui.library.SheetTitle
import com.radioactive11.rezo.ui.library.shareText
import com.radioactive11.rezo.ui.player.shareSong as shareSongSheet
import com.radioactive11.rezo.ui.player.showOutputSwitcher
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.shell.Route
import kotlinx.coroutines.launch

/**
 * Shows [menus]' long-press menu, filled in from the app's stores (is the song liked, the artist
 * followed, the playlist pinned), and whatever the menu opens once it has closed. The app shell
 * puts one over everything.
 */
@Composable
fun ItemMenuHost(menus: ItemMenus) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val doer = remember(menus, navigator, context) { AppMenuDoer(menus, navigator, context) }

    val request = menus.request
    if (request != null) {
        val liked by AppGraph.likes.liked.collectAsStateWithLifecycle()
        val library by AppGraph.library.state.collectAsStateWithLifecycle()
        val player by AppGraph.player.state.collectAsStateWithLifecycle()

        // The playlist as the library has it now (its invite link may have changed since the
        // screen drew it).
        val subject = when (val asked = request.subject) {
            is MenuSubject.Playlist -> library.playlist(asked.playlist.id)?.let(MenuSubject::Playlist) ?: asked
            else -> asked
        }
        val track = subject.likeableTrack
        LaunchedEffect(track?.id) { track?.let { AppGraph.likes.load(listOf(it.id)) } }

        val facts = MenuFacts(
            liked = track != null && track.id in liked,
            following = subject is MenuSubject.Artist && library.isFollowing(subject.artist.amId),
            pinned = when (subject) {
                is MenuSubject.Artist -> LibraryItem.id(subject.artist) in library.pins
                is MenuSubject.Playlist -> library.isPinned(subject.playlist)
                else -> false
            },
            sleepTimer = player.sleepTimer,
        )
        val content = menuContent(request.copy(subject = subject), facts, resources, doer)
        // A new sheet for each menu, so one never opens half-way through another's closing.
        key(request) { ItemMenuSheet(subject, content, onDismiss = menus::close) }
    }

    // What the menu opened, once the menu itself has gone.
    if (request == null) FollowUps(menus)
}

@Composable
private fun FollowUps(menus: ItemMenus) {
    val done = { menus.followUp = null }
    when (val next = menus.followUp) {
        is ItemMenus.FollowUp.AddToPlaylist -> AddToPlaylistFromMenu(
            source = next.source,
            single = next.single,
            onNewPlaylist = { menus.followUp = ItemMenus.FollowUp.NewPlaylist(next.source) },
            onDismiss = done,
        )
        is ItemMenus.FollowUp.NewPlaylist -> NewPlaylistFromMenu(
            source = next.source,
            onInvite = { menus.followUp = ItemMenus.FollowUp.Invite(it.id) },
            onDismiss = done,
        )
        is ItemMenus.FollowUp.Invite -> InviteSheetHost(playlistId = next.playlistId, onDismiss = done)
        ItemMenus.FollowUp.SleepTimer -> SleepTimerSheet(onDismiss = done)
        is ItemMenus.FollowUp.Delete -> DeletePlaylistDialog(
            title = next.playlist.title,
            shared = next.playlist.memberCount > 0,
            onDelete = {
                done()
                AppGraph.library.remove(next.playlist)
            },
            onDismiss = done,
        )
        is ItemMenus.FollowUp.Leave -> LeavePlaylistDialog(
            title = next.playlist.title,
            onLeave = {
                done()
                AppGraph.library.remove(next.playlist)
            },
            onDismiss = done,
        )
        null -> Unit
    }
}

// MARK: - Add to playlist

// Your playlists and the ones you joined, most recently changed first, with New playlist… on top.
// A single song gets a tick where it already is.
@Composable
private fun AddToPlaylistFromMenu(source: SongSource, single: Track?, onNewPlaylist: () -> Unit, onDismiss: () -> Unit) {
    val library = AppGraph.library
    val state by library.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var contains by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var adding by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(single?.id) { if (single != null) contains = library.playlistsContaining(single.id) }

    AddToPlaylistSheet(
        playlists = state.recentPlaylists,
        contains = contains,
        adding = adding,
        onDismiss = onDismiss,
        onNewPlaylist = onNewPlaylist,
        onPick = { playlist, close ->
            if (contains[playlist.id] == true) {
                AppGraph.notices.show(context.getString(R.string.engine_already_in, playlist.title))
            } else if (adding == null) {
                adding = playlist.id
                scope.launch {
                    val tracks = loadSongs(context, source)
                    val done = tracks != null && library.addToPlaylist(tracks, playlist)
                    adding = null
                    if (done) close()
                }
            }
        },
    )
}

// New playlist, then the songs go in it. A collaborative one goes on to Invite people.
@Composable
private fun NewPlaylistFromMenu(source: SongSource, onInvite: (Playlist) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    NewPlaylistSheet(
        onDismiss = onDismiss,
        creating = creating,
        onCreate = { title, collaborative ->
            creating = true
            scope.launch {
                val playlist = AppGraph.library.create(title, collaborative)
                creating = false
                if (playlist == null) return@launch
                // The songs go in while the sheet goes (or Invite opens).
                AppGraph.scope.launch {
                    loadSongs(context, source)?.let { AppGraph.library.addToPlaylist(it, playlist) }
                }
                if (collaborative) onInvite(playlist) else onDismiss()
            }
        },
    )
}

// MARK: - Sleep timer

// 15 minutes, 30 minutes, 1 hour, End of song (the one that's set ticked), and Turn off when one is.
@Composable
private fun SleepTimerSheet(onDismiss: () -> Unit) {
    val player = AppGraph.player
    val state by player.state.collectAsStateWithLifecycle()
    RezoSheet(onDismiss = onDismiss) { close ->
        SheetTitle(stringResource(R.string.menu_sleep_timer))
        SleepTimer.entries.forEach { timer ->
            val chosen = state.sleepTimer == timer
            SheetRow(
                label = stringResource(timer.label),
                labelColour = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                trailing = if (chosen) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                } else {
                    null
                },
                modifier = Modifier.clickable(role = Role.RadioButton) {
                    player.setSleepTimer(timer)
                    close()
                },
            )
        }
        if (state.sleepTimer != null) {
            SheetAction(
                R.drawable.ic_close,
                stringResource(R.string.menu_sleep_turn_off),
                onClick = {
                    player.setSleepTimer(null)
                    close()
                },
                destructive = true,
            )
        }
    }
}

// "Leave “Late nights”?" (Delete has the playlist page's own).
@Composable
private fun LeavePlaylistDialog(title: String, onLeave: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_leave_title, title)) },
        text = { Text(stringResource(R.string.menu_leave_message)) },
        confirmButton = {
            TextButton(onClick = onLeave) {
                Text(stringResource(R.string.menu_leave_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.menu_cancel)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

// MARK: - Doing it

// The songs behind a menu, or null (with a notice) when they couldn't load or there are none.
private suspend fun loadSongs(context: Context, source: SongSource): List<Track>? {
    val tracks = try {
        AppGraph.catalog.songs(source)
    } catch (_: ApiError) {
        AppGraph.notices.show(context.getString(R.string.menu_songs_failed))
        return null
    }
    if (tracks.isEmpty()) {
        AppGraph.notices.show(context.getString(R.string.menu_no_songs))
        return null
    }
    return tracks
}

// What the rows do, through the app's player, library and pages. Work that takes a moment runs on
// the app's scope, so it finishes after the sheet has gone.
internal class AppMenuDoer(
    private val menus: ItemMenus,
    private val navigator: Navigator,
    private val context: Context,
) : MenuDoer {
    private val scope = AppGraph.scope
    private val player get() = AppGraph.player
    private val library get() = AppGraph.library

    private fun say(@StringRes text: Int, vararg args: Any) = AppGraph.notices.show(context.getString(text, *args))

    private fun withSongs(source: SongSource, use: (List<Track>) -> Unit) {
        if (source is SongSource.Tracks) return use(source.tracks)
        scope.launch { loadSongs(context, source)?.let(use) }
    }

    override fun like(track: Track, liked: Boolean) {
        scope.launch { if (AppGraph.likes.set(track, liked)) say(if (liked) R.string.menu_liked else R.string.menu_unliked) }
    }

    override fun likeAll(source: SongSource) {
        scope.launch {
            val tracks = loadSongs(context, source) ?: return@launch
            val likes = AppGraph.likes
            likes.load(tracks.map { it.id })
            val unliked = tracks.filter { !likes.isLiked(it.id) }
            if (unliked.isEmpty()) return@launch say(R.string.menu_all_liked)
            val liked = unliked.count { likes.set(it, liked = true) }
            if (liked > 0) AppGraph.notices.show(context.resources.getQuantityString(R.plurals.menu_liked_many, liked, liked))
        }
    }

    override fun play(source: SongSource, shuffled: Boolean, from: String) = withSongs(source) { player.startList(it, shuffled, from) }

    override fun playNext(source: SongSource, from: String) = withSongs(source) { player.playNext(it, from) }

    override fun addToQueue(source: SongSource, from: String) = withSongs(source) { player.addToQueue(it, from) }

    override fun addToPlaylist(source: SongSource, single: Track?) {
        menus.followUp = ItemMenus.FollowUp.AddToPlaylist(source, single)
    }

    override fun share(url: String, title: String) = context.shareLink(url, title)

    override fun shareSong(track: Track) = shareSongSheet(context, track)

    override fun shareLyric(line: LyricMenuLine) {
        val track = line.track
        context.shareText(context.getString(R.string.menu_lyric_share_text, line.text, track.title, track.artist, track.shareUrl), track.title)
    }

    override fun shareInvite(playlist: Playlist) {
        val link = playlist.inviteUrl ?: return
        context.shareText(link, context.getString(R.string.library_share_subject, playlist.title))
    }

    // Song radio: the song, then up to 8 like it. For the song that's on, it keeps playing and
    // they come after it. Finding them takes a moment, so a spinner says it's starting until the
    // result replaces it.
    override fun songRadio(track: Track) {
        AppGraph.notices.working(context.getString(R.string.menu_song_radio_starting))
        scope.launch {
            val similar = try {
                AppGraph.catalog.songRadio(track)
            } catch (_: ApiError) {
                return@launch say(R.string.menu_radio_failed)
            }
            if (similar.isEmpty()) return@launch say(R.string.menu_no_song_radio)
            val name = context.getString(R.string.menu_radio_name, track.title)
            if (player.track?.id == track.id) {
                player.continueWith(similar, name)
            } else {
                player.startList(listOf(track) + similar, shuffled = false, from = name)
            }
            say(R.string.menu_song_radio_started)
        }
    }

    override fun artistRadio(artist: Artist) {
        AppGraph.notices.working(context.getString(R.string.menu_artist_radio_starting))
        scope.launch {
            val tracks = try {
                AppGraph.catalog.artistRadio(artist.amId)
            } catch (_: ApiError) {
                return@launch say(R.string.menu_radio_failed)
            }
            if (tracks.isEmpty()) return@launch say(R.string.menu_no_artist_radio, artist.title)
            player.startList(tracks, shuffled = false, from = context.getString(R.string.menu_radio_name, artist.title))
            say(R.string.menu_artist_radio_started)
        }
    }

    // Pages open under Now Playing, so it gets out of the way first.
    private fun openPage(route: Route) {
        navigator.closeNowPlaying()
        navigator.open(route)
    }

    override fun goToAlbum(id: String, title: String?) = openPage(Route.Album(id, title))

    override fun goToArtist(id: String, name: String?) = openPage(Route.Artist(id, name))

    // An album's artist, from the list it was in, else from its songs.
    override fun goToAlbumArtist(album: MenuAlbum) {
        album.artistId?.let { return goToArtist(it, album.artist) }
        scope.launch {
            val id = try {
                AppGraph.catalog.albumTracks(album.id).firstNotNullOfOrNull { it.artistId }
            } catch (_: ApiError) {
                null
            }
            if (id != null) goToArtist(id, album.artist) else say(R.string.menu_artist_failed)
        }
    }

    override fun follow(artist: Artist) {
        scope.launch { library.follow(artist) }
    }

    override fun togglePin(itemId: String) = library.togglePin(itemId)

    override fun editPlaylist(playlist: Playlist) = openPage(Route.Playlist(playlist.id, playlist.title, edit = true))

    override fun invite(playlist: Playlist) {
        menus.followUp = ItemMenus.FollowUp.Invite(playlist.id)
    }

    override fun turnOffInvite(playlist: Playlist) {
        scope.launch { library.turnOffInvite(playlist) }
    }

    override fun makeCollaborative(playlist: Playlist) {
        scope.launch { library.makeCollaborative(playlist) }
    }

    override fun delete(playlist: Playlist) {
        menus.followUp = ItemMenus.FollowUp.Delete(playlist)
    }

    override fun leave(playlist: Playlist) {
        menus.followUp = ItemMenus.FollowUp.Leave(playlist)
    }

    override fun copy(text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.menu_lyrics), text))
        // Android 13 and newer say "Copied" themselves.
        if (Build.VERSION.SDK_INT < 33) say(R.string.menu_lyric_copied)
    }

    override fun playNow(item: QueueItem) = player.playNow(item.id)

    override fun moveToTop(item: QueueItem) = player.moveToTop(item.id)

    override fun removeFromQueue(item: QueueItem) {
        val undo = player.removeFromQueue(item.id) ?: return
        AppGraph.notices.show(context.getString(R.string.menu_removed_from_queue), seconds = 2.8, undo = undo)
    }

    override fun openLyrics() = navigator.openNowPlaying(showLyrics = true)

    override fun sleepTimer() {
        menus.followUp = ItemMenus.FollowUp.SleepTimer
    }

    override fun playOn() = showOutputSwitcher(context)
}
