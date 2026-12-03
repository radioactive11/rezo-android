package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.ui.library.AddSongsState
import com.radioactive11.rezo.ui.library.AddSongsSheet
import com.radioactive11.rezo.ui.library.DeletePlaylistDialog
import com.radioactive11.rezo.ui.library.LibrarySamples
import com.radioactive11.rezo.ui.library.PlaylistActions
import com.radioactive11.rezo.ui.library.PlaylistContent
import com.radioactive11.rezo.ui.library.PlaylistOptionsSheet
import com.radioactive11.rezo.ui.library.PlaylistPhase
import com.radioactive11.rezo.ui.library.PlaylistSamples
import com.radioactive11.rezo.ui.library.PlaylistUiState
import com.radioactive11.rezo.ui.library.SongOptionsSheet
import com.radioactive11.rezo.data.model.SongResult
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// A playlist's page: loaded, being edited, empty, as a member of someone else's, Liked songs,
// loading, missing, and its sheets.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaylistScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun loaded() = screenshots.captureScreen("playlist_loaded") { Playlist(PlaylistSamples.loaded, playing = "s1") }

    @Test
    fun editing() = screenshots.captureScreen("playlist_editing") { Playlist(PlaylistSamples.editing) }

    @Test
    fun empty() = screenshots.captureScreen("playlist_empty") { Playlist(PlaylistSamples.empty) }

    @Test
    fun member() = screenshots.captureScreen("playlist_member") { Playlist(PlaylistSamples.member) }

    @Test
    fun liked() = screenshots.captureScreen("playlist_liked") {
        Playlist(PlaylistSamples.liked, liked = PlaylistSamples.liked.songs.map { it.amId }.toSet())
    }

    @Test
    fun noMatch() = screenshots.captureScreen("playlist_no_match") {
        Playlist(PlaylistSamples.loaded.copy(query = "zzz", view = emptyList()))
    }

    @Test
    fun loading() = screenshots.captureScreen("playlist_loading") { Playlist(PlaylistUiState(title = "Late nights")) }

    @Test
    fun songsLoading() = screenshots.captureScreen("playlist_songs_loading") {
        Playlist(PlaylistSamples.loaded.copy(songs = emptyList(), view = emptyList(), songsLoaded = false, suggestions = emptyList(), loadingSuggestions = true))
    }

    @Test
    fun missing() = screenshots.captureScreen("playlist_missing") { Playlist(PlaylistUiState(phase = PlaylistPhase.MISSING)) }

    @Test
    fun options() = screenshots.captureWithSheets("playlist_sheet_options") {
        Playlist(PlaylistSamples.loaded)
        PlaylistOptionsSheet(
            title = "Late nights",
            stats = "10 songs · 39 min",
            covers = PlaylistSamples.loaded.covers,
            mine = true,
            canShare = true,
            onDismiss = {},
            onEdit = {},
            onInvite = {},
            onShare = {},
            onDelete = {},
            onLeave = {},
        )
    }

    @Test
    fun songOptions() = screenshots.captureWithSheets("playlist_sheet_song") {
        val song = PlaylistSamples.loaded.songs[1]
        Playlist(PlaylistSamples.loaded)
        SongOptionsSheet(
            song = song,
            subtitle = "Okomi · added by Priya Shah",
            liked = true,
            canRemove = true,
            onDismiss = {},
            onPlayNext = {},
            onAddToQueue = {},
            onAddToPlaylist = {},
            onToggleLike = {},
            onGoToAlbum = {},
            onGoToArtist = {},
            onRemove = {},
        )
    }

    @Test
    fun addSongs() = screenshots.captureWithSheets("playlist_sheet_add_songs") {
        Playlist(PlaylistSamples.empty)
        AddSongsSheet(
            state = AddSongsState(
                query = "okomi",
                results = LibrarySamples.songs(4).map {
                    SongResult(amId = it.amId, name = it.name, artistName = it.artistName, image = it.image)
                },
            ),
            inPlaylist = setOf("s1"),
            playlistName = "Saturday kitchen",
            onQuery = {},
            onAdd = {},
            onDismiss = {},
        )
    }

    @Test
    fun deleteConfirm() = screenshots.captureWithSheets("playlist_delete_dialog") {
        Playlist(PlaylistSamples.loaded)
        DeletePlaylistDialog(title = "Late nights", shared = true, onDelete = {}, onDismiss = {})
    }
}

@Composable
private fun Playlist(state: PlaylistUiState, playing: String? = null, liked: Set<String> = setOf("s0", "s3")) {
    PlaylistContent(
        state = state,
        nowPlayingId = playing,
        isPlaying = playing != null,
        shuffleOn = false,
        liked = liked,
        actions = PlaylistActions(),
    )
}
