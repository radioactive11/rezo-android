package com.radioactive11.rezo.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Shapes from the Rezo music service API (/api/v1), as the iPhone app's API/Models.swift (and
// rezo-web's lib/api types) describe them. Only the fields the app uses. The server's keys are
// snake_case (am_id); a field that's nullable here can be missing or null in the JSON.

// An artist: GET /api/v1/artists/following and /artists/similar (one item each), and
// GET /api/v1/artists?am_id=…, which also carries the About details and, once the backend has
// them cached, the editorial media.
@Serializable
data class Artist(
    // Apple Music artist id: the identifier used throughout.
    @SerialName("am_id") val amId: String,
    val title: String,
    // Artwork URL. Empty or missing for some artists.
    val image: String? = null,
    @SerialName("genre_names") val genreNames: List<String>? = null,
    // Plain text, paragraphs separated by "\n\n".
    val bio: String? = null,
    // Hometown, or where a band formed ("West Reading, PA, United States").
    val origin: String? = null,
    // Ready to show: a person's birth date ("13 December 1989"), a group's year ("2012").
    @SerialName("born_or_formed") val bornOrFormed: String? = null,
    // True for bands and duos.
    @SerialName("is_group") val isGroup: Boolean? = null,
    // Apple's editorial media: a looping HLS video, the name as a logo, a wide background image.
    @SerialName("editorial_video") val editorialVideo: String? = null,
    @SerialName("editorial_artwork") val editorialArtwork: String? = null,
    @SerialName("editorial_hero") val editorialHero: String? = null,
) {
    val id: String get() = amId

    // The artist's page on the website, for sharing.
    val shareUrl: String get() = ShareLinks.artist(amId)
}

// One artist in POST /api/v1/artists/follow's body: only the documented fields.
@Serializable
data class FollowRequest(
    @SerialName("am_id") val amId: String,
    val title: String,
    val image: String?,
    @SerialName("genre_names") val genreNames: List<String>?,
) {
    constructor(artist: Artist) : this(artist.amId, artist.title, artist.image, artist.genreNames)
}

// GET /api/v1/artists/editorial?am_id=… Every field is optional.
@Serializable
data class ArtistEditorial(
    @SerialName("editorial_video") val editorialVideo: String? = null,
    @SerialName("editorial_artwork") val editorialArtwork: String? = null,
    @SerialName("editorial_hero") val editorialHero: String? = null,
)

// POST /api/v1/artists/follow. Empty lists can arrive as null.
@Serializable
data class FollowResult(
    val followed: List<Artist>? = null,
    // Artists the backend couldn't match to its catalogue.
    val skipped: List<Artist>? = null,
)

// One of an artist's releases (GET /api/v1/artists/albums, one item).
@Serializable
data class ArtistAlbum(
    @SerialName("am_id") val amId: String,
    // Apple's title, with " - EP" or " - Single" on the end for those.
    val title: String,
    val image: String,
    // "YYYY-MM-DD", or just "YYYY".
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("track_count") val trackCount: Int? = null,
    @SerialName("is_single") val isSingle: Boolean? = null,
    @SerialName("record_label") val recordLabel: String? = null,
    @SerialName("genre_names") val genreNames: List<String>? = null,
)

// GET /api/v1/artists/albums?am_id=…&cursor=…: one page (up to 25) of an artist's releases, in
// Apple's order. `nextCursor` is missing on the last page. The old server sent a plain list (or
// null), which RezoApi turns into one page.
@Serializable
data class AlbumsPage(
    val albums: List<ArtistAlbum> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

// GET /api/v1/albums/tracks?am_id=…: an album with its songs. Genre, release date and label
// aren't sent (yet); the artist's release list has them.
@Serializable
data class AlbumWithTracks(
    @SerialName("am_id") val amId: String,
    // Apple's title, with " - EP" or " - Single" on the end for those.
    val title: String,
    @SerialName("artist_name") val artistName: String? = null,
    val image: String,
    // The moving cover: a looping HLS video.
    @SerialName("anim_image") val animImage: String? = null,
    val tracks: List<AlbumTrack>? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("record_label") val recordLabel: String? = null,
    @SerialName("is_single") val isSingle: Boolean? = null,
)

@Serializable
data class AlbumTrack(
    @SerialName("am_id") val amId: String,
    val name: String,
    // Includes featured artists, as Apple writes it.
    @SerialName("artist_name") val artistName: String? = null,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("artist_ids") val artistIds: List<String>? = null,
    @SerialName("duration_ms") val durationMs: Int? = null,
    @SerialName("track_number") val trackNumber: Int? = null,
    @SerialName("disc_number") val discNumber: Int? = null,
)

// GET /api/v1/albums?am_id=…: only its moving covers are used (HLS links), the square one and the
// tall 3:4 one. Either can be missing or empty.
@Serializable
data class AlbumDetails(
    @SerialName("anim_image") val animImage: String? = null,
    @SerialName("anim_image_tall") val animImageTall: String? = null,
)

// GET /api/v1/trending: Apple's charts. Empty lists can arrive as null.
@Serializable
data class Trending(
    @SerialName("songs_chart_name") val songsChartName: String? = null,
    @SerialName("albums_chart_name") val albumsChartName: String? = null,
    val songs: List<TrendingSong>? = null,
    val albums: List<TrendingAlbum>? = null,
    val playlists: List<TrendingPlaylist>? = null,
)

// An album in a chart (the albums chart, a genre's chart).
@Serializable
data class TrendingAlbum(
    @SerialName("am_id") val amId: String,
    val name: String,
    @SerialName("artist_name") val artistName: String,
    val image: String,
) {
    val id: String get() = amId
}

// One of Apple's top playlists.
@Serializable
data class TrendingPlaylist(
    @SerialName("am_id") val amId: String,
    val name: String,
    @SerialName("curator_name") val curatorName: String? = null,
    val image: String? = null,
) {
    val id: String get() = amId
}

// GET /api/v1/trending/playlists?am_id=…: one of Apple's top playlists with its songs (up to 300),
// in playlist order. The backend copies it from Apple every 6 hours; a 404 (or 400) means it has
// dropped off the chart. An empty list can arrive as null.
@Serializable
data class TopPlaylist(
    @SerialName("am_id") val amId: String,
    val name: String,
    @SerialName("curator_name") val curatorName: String? = null,
    // Can run to a few paragraphs.
    val description: String? = null,
    val image: String? = null,
    // When the backend made its copy (ISO 8601).
    @SerialName("refreshed_at") val refreshedAt: String? = null,
    val tracks: List<TrendingSong>? = null,
)

// GET /api/v1/genres/albums?genre_id=…: a genre's top albums, best first (up to 50). The backend
// copies the charts from Apple every 6 hours; a 404 means the genre is unknown or has none.
@Serializable
data class GenreChart(
    val id: String,
    val name: String,
    // When the backend made its copy (ISO 8601).
    @SerialName("refreshed_at") val refreshedAt: String? = null,
    val albums: List<TrendingAlbum>? = null,
)

// GET /api/v1/tracks/search?q=… and /tracks/similar (one item). Played through
// GET /api/v1/tracks/stream.
@Serializable
data class SongResult(
    @SerialName("am_id") val amId: String,
    @SerialName("album_id") val albumId: String? = null,
    val name: String,
    @SerialName("artist_name") val artistName: String,
    @SerialName("album_name") val albumName: String? = null,
    val image: String,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("artist_ids") val artistIds: List<String>? = null,
    @SerialName("duration_ms") val durationMs: Int? = null,
    @SerialName("preview_url") val previewUrl: String? = null,
)

// GET /api/v1/albums/search?q=… (one item; no release year).
@Serializable
data class AlbumResult(
    @SerialName("am_id") val amId: String,
    val title: String,
    @SerialName("artist_name") val artistName: String? = null,
    val image: String,
) {
    val id: String get() = amId
}

// A song in a chart (GET /api/v1/trending).
@Serializable
data class TrendingSong(
    @SerialName("am_id") val amId: String,
    val name: String,
    @SerialName("artist_name") val artistName: String,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("album_id") val albumId: String? = null,
    val image: String,
    // Apple's 30-second preview; used if the full stream fails.
    @SerialName("preview_url") val previewUrl: String? = null,
    // Length in milliseconds, e.g. 217625.
    @SerialName("duration_ms") val durationMs: Int? = null,
)

// GET /api/v1/artists/top-songs?am_id=… (one item).
@Serializable
data class TopSong(
    @SerialName("am_id") val amId: String,
    val name: String,
    @SerialName("artist_name") val artistName: String,
    @SerialName("album_id") val albumId: String? = null,
    @SerialName("album_name") val albumName: String? = null,
    // Album artwork.
    val image: String,
    // Ready to play; no separate /tracks/stream call needed.
    @SerialName("stream_url") val streamUrl: String? = null,
    @SerialName("duration_ms") val durationMs: Int? = null,
)

// GET /api/v1/genres (one item), sorted by name. `image` is the cover of the genre's #1 album; it's
// missing when the genre has no chart (as for "Music", the whole catalogue).
@Serializable
data class Genre(
    val id: String,
    val name: String,
    // The genre it sits under ("Pop" under "Music"; K-Pop under "Pop").
    @SerialName("parent_id") val parentId: String? = null,
    @SerialName("parent_name") val parentName: String? = null,
    val image: String? = null,
)

// GET /api/v1/tracks/stream?am_id=…
@Serializable
data class StreamResult(
    @SerialName("stream_url") val streamUrl: String? = null,
)

// GET /api/v1/tracks?am_id=…: one song. Only its album is read (a rezo://track link opens it).
@Serializable
data class SongAlbum(
    @SerialName("album_id") val albumId: String? = null,
)

// A song in Home's lists, whichever list it came from, with its place in that list.
data class RankedSong(val track: Track, val rank: Int) {
    val id: String get() = track.id
}
