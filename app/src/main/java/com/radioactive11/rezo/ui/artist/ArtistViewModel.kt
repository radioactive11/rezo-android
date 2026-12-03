package com.radioactive11.rezo.ui.artist

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.components.Loadable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Everything the artist page shows (the iPhone app's ArtistModel). Each part loads on its own, so a
 * slow or failed one doesn't hold up the rest.
 */
@Immutable
data class ArtistState(
    val id: String,
    // The name the link that opened the page knew, shown until the artist loads.
    val routeName: String? = null,
    val artist: Loadable<Artist> = Loadable.Loading,
    val topSongs: Loadable<List<Track>> = Loadable.Loading,
    // Newest first.
    val releases: Loadable<List<Release>> = Loadable.Loading,
    val similar: Loadable<List<Artist>> = Loadable.Loading,
    // Apple's editorial media: a looping video, the name as a logo, a wide background image.
    val videoUrl: String? = null,
    val logoUrl: String? = null,
    val heroUrl: String? = null,
    // The server says you follow them (the library's list says so too, once it has loaded).
    val followedOnServer: Boolean = false,
    // The Latest release card's songs are being looked up, to play them.
    val loadingRelease: String? = null,
) {
    val name: String get() = artist.valueOrNull?.title ?: routeName.orEmpty()

    // The hero's still: the artist's photo, else the wide background image, else the latest cover.
    val photoUrl: String?
        get() = artist.valueOrNull?.image?.ifEmpty { null } ?: heroUrl ?: releases.valueOrNull?.firstOrNull()?.image

    // About's wide photo: the background image, else the photo above.
    val aboutPhotoUrl: String? get() = heroUrl ?: photoUrl

    val latestRelease: Release? get() = releases.valueOrNull?.firstOrNull()
}

class ArtistViewModel(
    private val id: String,
    name: String?,
    private val app: Application,
) : ViewModel() {
    private val _state = MutableStateFlow(ArtistState(id = id, routeName = name))
    val state: StateFlow<ArtistState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        load()
    }

    // Loads the page, or loads it again after it failed (Try again).
    fun load() {
        loading?.cancel()
        _state.update { ArtistState(id = id, routeName = it.routeName, followedOnServer = it.followedOnServer) }
        loading = viewModelScope.launch {
            launch { loadArtist() }
            launch { loadTopSongs() }
            launch { loadReleases() }
            launch { loadSimilar() }
            launch { loadFollowing() }
        }
    }

    // Shown as followed straight away (the library does that, and puts it back if the server says
    // no). The server can't unfollow yet, so there's no way back from here.
    fun follow() {
        val artist = _state.value.artist.valueOrNull ?: return
        viewModelScope.launch { AppGraph.library.follow(artist) }
    }

    // MARK: Playing

    private val topSongsFrom: String
        get() = app.getString(R.string.artist_top_songs_from, _state.value.name)

    // Play: the top songs from #1, or pause / resume when they're what's on.
    fun play() {
        val songs = _state.value.topSongs.valueOrNull.orEmpty()
        val player = AppGraph.player
        when {
            songs.any { it.id == player.state.value.track?.id } -> player.toggle()
            songs.isNotEmpty() -> player.startList(songs, shuffled = false, from = topSongsFrom)
        }
    }

    // Shuffle: the top songs in a random order, with shuffle left on.
    fun shuffle() {
        val songs = _state.value.topSongs.valueOrNull.orEmpty()
        if (songs.isNotEmpty()) AppGraph.player.startList(songs, shuffled = true, from = topSongsFrom)
    }

    // A Popular row: that song, with the rest of the top songs after it.
    fun playSong(index: Int) {
        val songs = _state.value.topSongs.valueOrNull.orEmpty()
        AppGraph.player.play(songs, index, from = topSongsFrom)
    }

    // The Latest release card's button: its songs are looked up when it's played.
    fun playRelease(release: Release) {
        val player = AppGraph.player
        if (player.state.value.track?.albumId == release.id) {
            player.toggle()
            return
        }
        if (_state.value.loadingRelease != null) return
        _state.update { it.copy(loadingRelease = release.id) }
        viewModelScope.launch {
            try {
                val tracks = AppGraph.catalog.albumTracks(release.id)
                if (tracks.isEmpty()) {
                    AppGraph.notices.show(app.getString(R.string.artist_release_no_songs))
                } else {
                    player.startList(tracks, shuffled = false, from = release.title)
                }
            } catch (_: ApiError) {
                AppGraph.notices.show(app.getString(R.string.artist_release_failed))
            } finally {
                _state.update { it.copy(loadingRelease = null) }
            }
        }
    }

    // MARK: Loading

    private suspend fun loadArtist() {
        val artist = try {
            AppGraph.api.artist(id)
        } catch (_: ApiError) {
            _state.update { it.copy(artist = Loadable.Failed) }
            return
        }
        _state.update { it.copy(artist = Loadable.Loaded(artist)) }
        var video = artist.editorialVideo
        var logo = artist.editorialArtwork
        var hero = artist.editorialHero
        // Not cached by the server yet: ask for it (which also caches it).
        if (video == null && logo == null && hero == null) {
            try {
                val editorial = AppGraph.api.artistEditorial(id)
                video = editorial.editorialVideo
                logo = editorial.editorialArtwork
                hero = editorial.editorialHero
            } catch (_: ApiError) {
                // The page works without it.
            }
        }
        _state.update { it.copy(videoUrl = usable(video), logoUrl = usable(logo), heroUrl = usable(hero)) }
    }

    private suspend fun loadTopSongs() {
        val songs = try {
            AppGraph.api.artistTopSongs(id).distinctBy { it.amId }.map { it.toTrack(id) }
        } catch (_: ApiError) {
            _state.update { it.copy(topSongs = Loadable.Failed) }
            return
        }
        _state.update { it.copy(topSongs = Loadable.Loaded(songs)) }
    }

    // The first page shows as soon as it arrives; the rest follow, each added to the list. A
    // failed later page stops there and keeps what arrived.
    private suspend fun loadReleases() {
        AppGraph.api.artistAlbumsPaged(id)
            .catch { error ->
                if (error !is ApiError) throw error
                _state.update { it.copy(releases = Loadable.Failed) }
            }
            .collect { albums ->
                _state.update { it.copy(releases = Loadable.Loaded(Release.newestFirst(albums.map(::Release)))) }
            }
    }

    private suspend fun loadSimilar() {
        val artists = try {
            AppGraph.api.similarArtists(id).distinctBy { it.amId }.filter { it.amId != id }
        } catch (_: ApiError) {
            _state.update { it.copy(similar = Loadable.Failed) }
            return
        }
        _state.update { it.copy(similar = Loadable.Loaded(artists)) }
    }

    // Only decides the Follow button, so the page works without it. The library already knows,
    // once it has loaded.
    private suspend fun loadFollowing() {
        if (AppGraph.library.state.value.phase == LibraryPhase.LOADED) return
        val followed = try {
            AppGraph.api.followedArtists()
        } catch (_: ApiError) {
            return
        }
        if (followed.any { it.amId == id }) _state.update { it.copy(followedOnServer = true) }
    }

    private companion object {
        // Editorial links the server couldn't fully fill in (an Apple template still holding a
        // "{c}" placeholder) can't load, so they count as missing.
        fun usable(link: String?): String? = link?.takeIf { it.isNotEmpty() && '{' !in it }
    }
}
