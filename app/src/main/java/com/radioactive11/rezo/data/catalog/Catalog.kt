package com.radioactive11.rezo.data.catalog

import com.radioactive11.rezo.data.api.ApiError
import com.radioactive11.rezo.data.api.RezoApi
import com.radioactive11.rezo.data.model.AlbumWithTracks
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.data.model.toTracks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Lookups several screens share, each kept for the session so a second visit is instant: albums'
// songs, albums' moving covers, the songs behind a menu, and song or artist radio.
class Catalog(private val api: RezoApi, private val scope: CoroutineScope) {
    // MARK: Albums' songs (the iPhone app's Tracklists)

    // GET /api/v1/albums/tracks, each loaded once per session and shared, so an album that's been
    // loaded starts straight away afterwards. A failed load is tried again next time.
    private val albums = mutableMapOf<String, Deferred<AlbumWithTracks>>()

    suspend fun album(id: String): AlbumWithTracks = withContext(Dispatchers.Main.immediate) {
        val load = albums.getOrPut(id) { scope.async { api.albumTracks(id) } }
        try {
            load.await()
        } catch (e: ApiError) {
            if (albums[id] === load) albums.remove(id)
            throw e
        }
    }

    suspend fun albumTracks(id: String): List<Track> = album(id).toTracks()

    // Starts loading in the background, so a later play is instant.
    fun prefetchAlbums(ids: List<String>) {
        for (id in ids) {
            if (id !in albums) scope.launch { runCatchingApi { album(id) } }
        }
    }

    // MARK: Albums' moving covers (the iPhone app's AlbumMotion)

    // An album's HLS moving covers: the square one, and the tall (3:4) one. Either can be missing.
    // MotionArtwork picks whichever suits the space it fills.
    data class MotionCovers(val albumId: String, val square: String?, val tall: String?)

    private val motion = mutableMapOf<String, MotionCovers>()

    // GET /api/v1/albums?am_id=… → its moving covers; null when the look-up failed (which isn't
    // remembered, so it's tried again next time).
    suspend fun motionCovers(albumId: String): MotionCovers? = withContext(Dispatchers.Main.immediate) {
        motion[albumId] ?: runCatchingApi { api.albumDetails(albumId) }?.let { details ->
            MotionCovers(albumId, playableLink(details.animImage), playableLink(details.animImageTall))
                .also { motion[albumId] = it }
        }
    }

    // Links still holding an Apple template's "{…}" can't load, so they count as missing.
    private fun playableLink(link: String?): String? = link?.takeIf { it.isNotEmpty() && '{' !in it }

    // The album's square moving cover, or null when it has none.
    suspend fun motionUrl(albumId: String): String? = motionCovers(albumId)?.square

    // MARK: The songs behind a menu (the iPhone app's SongSource)

    // Where a menu's songs come from, loaded when an action needs them.
    sealed interface SongSource {
        data class Tracks(val tracks: List<Track>) : SongSource
        data class Album(val id: String) : SongSource
        data class Playlist(val id: String) : SongSource

        // An artist's top songs.
        data class Artist(val id: String) : SongSource
    }

    suspend fun songs(source: SongSource): List<Track> = when (source) {
        is SongSource.Tracks -> source.tracks
        is SongSource.Album -> albumTracks(source.id)
        is SongSource.Playlist -> api.allPlaylistSongs(source.id).map { it.track }
        is SongSource.Artist -> api.artistTopSongs(source.id).map { it.toTrack(source.id) }
    }

    // MARK: Radio

    // Song radio: up to 8 songs like this one (GET /api/v1/tracks/similar), never the song itself.
    suspend fun songRadio(track: Track): List<Track> = api.similarSongs(track.id)

    // Artist radio: a few of the artist's own top songs and a few each from four similar artists,
    // mixed up.
    suspend fun artistRadio(artistId: String): List<Track> = coroutineScope {
        val similar = async { runCatchingApi { api.similarArtists(artistId) }.orEmpty() }
        val own = songs(SongSource.Artist(artistId))
        val others = similar.await().shuffled().take(4).map { artist ->
            async { runCatchingApi { songs(SongSource.Artist(artist.amId)) }.orEmpty().shuffled().take(3) }
        }.awaitAll()
        (own.shuffled().take(4) + others.flatten()).shuffled()
    }

    private suspend fun <T> runCatchingApi(block: suspend () -> T): T? = try {
        block()
    } catch (_: ApiError) {
        null
    }
}
