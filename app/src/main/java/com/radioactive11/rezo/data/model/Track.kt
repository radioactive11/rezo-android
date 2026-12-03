package com.radioactive11.rezo.data.model

import kotlinx.serialization.Serializable

// Something the player can play (rezo-web's Track). `streamUrl` when the API already gave one
// (top songs); otherwise it's looked up when the song plays. Serializable so it can be kept on
// the phone (recent searches) or passed between screens.
@Serializable
data class Track(
    // The song's Apple Music id (am_id).
    val id: String,
    val title: String,
    val artist: String,
    // Cover link (see Artwork).
    val image: String,
    // The main artist's Apple Music id, when known.
    val artistId: String? = null,
    // The album's Apple Music id, when known: its moving cover comes from GET /api/v1/albums.
    val albumId: String? = null,
    // The album's name, when known (the artist page shows it under the title).
    val album: String? = null,
    val streamUrl: String? = null,
    // Apple's 30-second preview, used if the full stream fails.
    val previewUrl: String? = null,
    // Known up front for some lists; otherwise it comes from the audio once it loads.
    val durationSec: Double? = null,
) {
    // The song's page on the website, for sharing.
    val shareUrl: String get() = ShareLinks.track(id)
}

// A chart song.
fun TrendingSong.toTrack(): Track = Track(
    id = amId,
    title = name,
    artist = artistName,
    image = image,
    artistId = artistId,
    albumId = albumId,
    previewUrl = previewUrl.orNullIfEmpty(),
    durationSec = durationMs.toSeconds(),
)

// One of an artist's top songs. `artistId`: the artist whose top songs these are.
fun TopSong.toTrack(artistId: String): Track = Track(
    id = amId,
    title = name,
    artist = artistName,
    image = image,
    artistId = artistId,
    albumId = albumId,
    album = albumName.orNullIfEmpty(),
    streamUrl = streamUrl.orNullIfEmpty(),
    durationSec = durationMs.toSeconds(),
)

// A song on an album (its cover, and its own artist when the album credits several).
fun AlbumTrack.toTrack(album: AlbumWithTracks): Track = Track(
    id = amId,
    title = name,
    artist = artistName.orNullIfEmpty() ?: album.artistName ?: "",
    image = album.image,
    artistId = artistId ?: artistIds?.firstOrNull(),
    albumId = album.amId,
    album = Release.plainTitle(album.title),
    durationSec = durationMs.toSeconds(),
)

// A song from search (or similar songs).
fun SongResult.toTrack(): Track = Track(
    id = amId,
    title = name,
    artist = artistName,
    image = image,
    artistId = artistId ?: artistIds?.firstOrNull(),
    albumId = albumId,
    album = albumName.orNullIfEmpty(),
    previewUrl = previewUrl.orNullIfEmpty(),
    durationSec = durationMs.toSeconds(),
)

// All of an album's songs, in its order.
fun AlbumWithTracks.toTracks(): List<Track> = tracks.orEmpty().map { it.toTrack(this) }

internal fun String?.orNullIfEmpty(): String? = this?.ifEmpty { null }

internal fun Int?.toSeconds(): Double? = this?.let { it / 1000.0 }
