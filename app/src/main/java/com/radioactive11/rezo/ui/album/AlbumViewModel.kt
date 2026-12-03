package com.radioactive11.rezo.ui.album

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.model.AlbumWithTracks
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.ArtistAlbum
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

// A song in the album's list, with its number and disc as the album has them.
@Immutable
data class AlbumEntry(val track: Track, val number: Int, val disc: Int) {
    val key: String get() = "$disc-$number-${track.id}"
}

/**
 * Everything the album page shows (the iPhone app's AlbumModel): the album with its songs, then its
 * main artist and their releases. The album's own request often has no genre, release date or
 * label, so those come from the artist's release list, which also fills "More by".
 */
@Immutable
data class AlbumState(
    val id: String,
    // The title the link that opened the page knew, shown until the album loads.
    val routeTitle: String? = null,
    val album: Loadable<AlbumWithTracks> = Loadable.Loading,
    val entries: List<AlbumEntry> = emptyList(),
    // The main artist on most of the songs (none on a compilation).
    val artistId: String? = null,
    val artist: Artist? = null,
    // The artist's releases, newest first.
    val releases: Loadable<List<Release>> = Loadable.Loading,
    // This album as the artist's release list has it, for the details its own request lacks.
    val listed: ArtistAlbum? = null,
    // The moving cover from GET /api/v1/albums, when the songs request doesn't carry one.
    val detailsMotionUrl: String? = null,
) {
    val tracks: List<Track> get() = entries.map { it.track }

    // Without Apple's " - EP" / " - Single".
    val title: String get() = Release.plainTitle(album.valueOrNull?.title ?: routeTitle.orEmpty())

    val artistName: String? get() = album.valueOrNull?.artistName?.ifEmpty { null } ?: artist?.title

    val image: String? get() = album.valueOrNull?.image?.ifEmpty { null }

    val releaseDate: String? get() = (album.valueOrNull?.releaseDate ?: listed?.releaseDate)?.ifEmpty { null }
    val label: String? get() = (album.valueOrNull?.recordLabel ?: listed?.recordLabel)?.ifEmpty { null }
    val year: String? get() = releaseDate?.take(4)

    val kind: Release.Kind?
        get() = album.valueOrNull?.let { Release.kind(it.title, it.isSingle ?: listed?.isSingle) }

    // Apple adds the catch-all "Music" to most genre lists, so that's skipped.
    val genre: String? get() = listed?.genreNames?.firstOrNull { it != "Music" }

    // The artist's other releases, newest first, up to 12.
    val moreBy: Loadable<List<Release>>
        get() = when (val all = releases) {
            is Loadable.Loaded -> Loadable.Loaded(all.value.filter { it.id != id }.take(12))
            else -> all
        }

    // The moving cover, when the album has one. Links still holding an Apple template's "{…}" can't
    // load, so they count as missing.
    val motionUrl: String?
        get() = album.valueOrNull?.animImage?.takeIf { it.isNotEmpty() && '{' !in it } ?: detailsMotionUrl

    // Albums on more than one disc show a heading before each.
    val isMultiDisc: Boolean get() = entries.distinctBy { it.disc }.size > 1
}

class AlbumViewModel(
    private val id: String,
    title: String?,
    private val app: Application,
) : ViewModel() {
    private val _state = MutableStateFlow(AlbumState(id = id, routeTitle = title))
    val state: StateFlow<AlbumState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        load()
    }

    // Loads the page, or loads it again after it failed (Try again).
    fun load() {
        loading?.cancel()
        _state.update { AlbumState(id = id, routeTitle = it.routeTitle) }
        loading = viewModelScope.launch {
            val album = try {
                AppGraph.catalog.album(id)
            } catch (_: ApiError) {
                _state.update { it.copy(album = Loadable.Failed) }
                return@launch
            }
            val entries = albumEntries(album)
            val artistId = mainArtist(entries)
            _state.update { it.copy(album = Loadable.Loaded(album), entries = entries, artistId = artistId) }

            // The hearts.
            launch { AppGraph.likes.load(entries.map { it.track.id }) }
            if (album.animImage.isNullOrEmpty()) {
                launch {
                    val motion = AppGraph.catalog.motionUrl(id)?.takeIf { '{' !in it }
                    _state.update { it.copy(detailsMotionUrl = motion) }
                }
            }
            if (artistId == null) {
                // A compilation: no one artist's releases to show.
                _state.update { it.copy(releases = Loadable.Failed) }
                return@launch
            }
            launch { loadArtist(artistId) }
            launch { loadReleases(artistId) }
        }
    }

    // MARK: Playing

    // Play: the album from track 1, or pause / resume when it's what's on.
    fun play() {
        val tracks = _state.value.tracks
        val player = AppGraph.player
        when {
            tracks.any { it.id == player.state.value.track?.id } -> player.toggle()
            tracks.isNotEmpty() -> player.startList(tracks, shuffled = false, from = _state.value.title)
        }
    }

    fun shuffle() {
        val tracks = _state.value.tracks
        if (tracks.isNotEmpty()) AppGraph.player.startList(tracks, shuffled = true, from = _state.value.title)
    }

    // A song: it, with the album after it. Tapping the one that's on pauses or resumes it.
    fun playTrack(index: Int) {
        AppGraph.player.play(_state.value.tracks, index, from = _state.value.title)
    }

    // The heart: likes or unlikes the song, saying so. The heart changes straight away; it goes back
    // (with a notice of its own) if the server says no.
    fun toggleLike(track: Track) {
        val likes = AppGraph.likes
        val wasLiked = likes.isLiked(track.id)
        viewModelScope.launch {
            if (likes.set(track, liked = !wasLiked)) {
                AppGraph.notices.show(app.getString(if (wasLiked) R.string.album_unliked else R.string.album_liked))
            }
        }
    }

    // MARK: Loading

    private suspend fun loadArtist(artistId: String) {
        try {
            val artist = AppGraph.api.artist(artistId)
            _state.update { it.copy(artist = artist) }
        } catch (_: ApiError) {
            // Only the small photo by the name needs it.
        }
    }

    private suspend fun loadReleases(artistId: String) {
        AppGraph.api.artistAlbumsPaged(artistId)
            .catch { error ->
                if (error !is ApiError) throw error
                _state.update { it.copy(releases = Loadable.Failed) }
            }
            .collect { albums ->
                _state.update {
                    it.copy(
                        releases = Loadable.Loaded(Release.newestFirst(albums.map(::Release))),
                        listed = albums.firstOrNull { album -> album.amId == id } ?: it.listed,
                    )
                }
            }
    }
}

// The album's songs, numbered and on their discs as the album has them.
internal fun albumEntries(album: AlbumWithTracks): List<AlbumEntry> = album.tracks.orEmpty().mapIndexed { i, song ->
    AlbumEntry(song.toTrack(album), number = song.trackNumber ?: (i + 1), disc = song.discNumber ?: 1)
}

// The artist on more than half of the songs.
internal fun mainArtist(entries: List<AlbumEntry>): String? = entries
    .mapNotNull { it.track.artistId }
    .groupingBy { it }
    .eachCount()
    .entries
    .firstOrNull { it.value * 2 > entries.size }
    ?.key
