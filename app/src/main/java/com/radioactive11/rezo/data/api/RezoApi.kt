package com.radioactive11.rezo.data.api

import com.radioactive11.rezo.data.model.AddSongsRequest
import com.radioactive11.rezo.data.model.AddSongsResult
import com.radioactive11.rezo.data.model.AlbumDetails
import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.AlbumWithTracks
import com.radioactive11.rezo.data.model.AlbumsPage
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.ArtistAlbum
import com.radioactive11.rezo.data.model.ArtistEditorial
import com.radioactive11.rezo.data.model.FollowRequest
import com.radioactive11.rezo.data.model.FollowResult
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.GenreChart
import com.radioactive11.rezo.data.model.InviteResult
import com.radioactive11.rezo.data.model.JoinRequest
import com.radioactive11.rezo.data.model.JoinedPlaylist
import com.radioactive11.rezo.data.model.LyricLine
import com.radioactive11.rezo.data.model.MoveSongRequest
import com.radioactive11.rezo.data.model.NewPlaylistRequest
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistChangeRequest
import com.radioactive11.rezo.data.model.PlaylistMembers
import com.radioactive11.rezo.data.model.PlaylistSong
import com.radioactive11.rezo.data.model.PlaylistSongPage
import com.radioactive11.rezo.data.model.SongAlbum
import com.radioactive11.rezo.data.model.SongResult
import com.radioactive11.rezo.data.model.StreamResult
import com.radioactive11.rezo.data.model.TopPlaylist
import com.radioactive11.rezo.data.model.TopSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.Trending
import com.radioactive11.rezo.data.model.toTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

// Every rezo-srv endpoint the app uses, one function each (the same calls the iPhone app makes).
// All of them throw ApiError when they fail. Lists the server sends as null come back empty.
class RezoApi(val client: ApiClient) {

    // MARK: Artists

    // GET /api/v1/artists/following: the artists you follow, newest follow first.
    suspend fun followedArtists(): List<Artist> = client.get<List<Artist>?>("/api/v1/artists/following").orEmpty()

    // GET /api/v1/artists?am_id=…: one artist, with About and (when cached) editorial media.
    suspend fun artist(amId: String): Artist = client.get("/api/v1/artists", "am_id" to amId)

    // GET /api/v1/artists/editorial?am_id=…: asks for (and caches) the editorial media.
    suspend fun artistEditorial(amId: String): ArtistEditorial = client.get("/api/v1/artists/editorial", "am_id" to amId)

    // GET /api/v1/artists/top-songs?am_id=…
    suspend fun artistTopSongs(amId: String): List<TopSong> =
        client.get<List<TopSong>?>("/api/v1/artists/top-songs", "am_id" to amId).orEmpty()

    // GET /api/v1/artists/albums?am_id=…&cursor=…: one page of the artist's releases. The old
    // server sent a plain list (or null) instead of a page; both become one page.
    suspend fun artistAlbums(amId: String, cursor: String? = null): AlbumsPage {
        val query = listOfNotNull("am_id" to amId, cursor?.let { "cursor" to it })
        val reply = client.get(query = query, path = "/api/v1/artists/albums", reply = JsonElement.serializer())
        return try {
            when (reply) {
                is JsonNull -> AlbumsPage()
                is JsonArray -> AlbumsPage(albums = client.json.decodeFromJsonElement(ListSerializer(ArtistAlbum.serializer()), reply))
                is JsonObject -> client.json.decodeFromJsonElement(AlbumsPage.serializer(), reply)
                else -> throw ApiError(0, "Unreadable reply")
            }
        } catch (e: SerializationException) {
            throw ApiError(0, "Unreadable reply: ${e.message}")
        }
    }

    // Every page of GET /api/v1/artists/albums, one after another: emits the releases so far
    // (each release once, in Apple's order) after every page, so a page can show as it arrives.
    // A failed first page throws; a failed later page stops there and keeps what arrived.
    fun artistAlbumsPaged(amId: String): Flow<List<ArtistAlbum>> = flow {
        val all = LinkedHashMap<String, ArtistAlbum>()
        var cursor: String? = null
        do {
            val page = try {
                artistAlbums(amId, cursor)
            } catch (e: ApiError) {
                if (all.isEmpty()) throw e
                return@flow
            }
            for (album in page.albums) all.putIfAbsent(album.amId, album)
            emit(all.values.toList())
            cursor = page.nextCursor?.ifEmpty { null }
        } while (cursor != null)
    }

    // GET /api/v1/artists/similar?am_id=…
    suspend fun similarArtists(amId: String): List<Artist> =
        client.get<List<Artist>?>("/api/v1/artists/similar", "am_id" to amId).orEmpty()

    // GET /api/v1/artists/search?q=…
    suspend fun searchArtists(query: String): List<Artist> =
        client.get<List<Artist>?>("/api/v1/artists/search", "q" to query).orEmpty()

    // POST /api/v1/artists/follow. The server has no way to unfollow yet.
    suspend fun followArtists(artists: List<Artist>): FollowResult =
        client.post("/api/v1/artists/follow", artists.map(::FollowRequest))

    // MARK: Albums

    // GET /api/v1/albums/tracks?am_id=…: an album with its songs.
    suspend fun albumTracks(amId: String): AlbumWithTracks = client.get("/api/v1/albums/tracks", "am_id" to amId)

    // GET /api/v1/albums?am_id=…: the album's moving covers.
    suspend fun albumDetails(amId: String): AlbumDetails = client.get("/api/v1/albums", "am_id" to amId)

    // GET /api/v1/albums/search?q=…
    suspend fun searchAlbums(query: String): List<AlbumResult> =
        client.get<List<AlbumResult>?>("/api/v1/albums/search", "q" to query).orEmpty()

    // MARK: Charts and genres

    // GET /api/v1/trending: Apple's charts.
    suspend fun trending(): Trending = client.get("/api/v1/trending")

    // GET /api/v1/trending/playlists?am_id=…: one top playlist and its songs.
    suspend fun topPlaylist(amId: String): TopPlaylist = client.get("/api/v1/trending/playlists", "am_id" to amId)

    // GET /api/v1/genres: every genre, sorted by name.
    suspend fun genres(): List<Genre> = client.get<List<Genre>?>("/api/v1/genres").orEmpty()

    // GET /api/v1/genres/albums?genre_id=…: a genre's top albums. A 404 means it has none.
    suspend fun genreChart(genreId: String): GenreChart = client.get("/api/v1/genres/albums", "genre_id" to genreId)

    // MARK: Songs

    // GET /api/v1/tracks/search?q=…
    suspend fun searchSongs(query: String): List<SongResult> =
        client.get<List<SongResult>?>("/api/v1/tracks/search", "q" to query).orEmpty()

    // GET /api/v1/tracks?am_id=…: the album a song is on (null if the server doesn't say). Public.
    suspend fun trackAlbumId(amId: String): String? =
        client.get<SongAlbum>("/api/v1/tracks", "am_id" to amId).albumId?.ifEmpty { null }

    // GET /api/v1/tracks/stream?am_id=…: a playable audio link for the song. `fresh` skips the
    // server's saved link, for when that one failed to play (links run out after about 12 hours).
    suspend fun streamUrl(amId: String, fresh: Boolean = false): String {
        val query = listOfNotNull("am_id" to amId, if (fresh) "fresh" to "1" else null)
        val result = client.get(query = query, path = "/api/v1/tracks/stream", reply = StreamResult.serializer())
        return result.streamUrl?.ifEmpty { null } ?: throw ApiError(0, "No stream URL for $amId")
    }

    // GET /api/v1/tracks/similar?am_id=…&exclude=…: up to 8 songs like `amId`, never the song
    // itself, and none of `exclude`. A different mix each call. The first call about a song can
    // take ~20 s.
    suspend fun similarSongs(amId: String, exclude: List<String> = emptyList()): List<Track> {
        val query = listOfNotNull("am_id" to amId, exclude.takeIf { it.isNotEmpty() }?.let { "exclude" to it.joinToString(",") })
        val songs = client.get(query = query, path = "/api/v1/tracks/similar", reply = nullableList(SongResult.serializer()))
        return songs.orEmpty().map { it.toTrack() }
    }

    // GET /api/v1/tracks/lyrics?am_id=…: the song's timed lines ([] when it has none).
    suspend fun lyrics(amId: String): List<LyricLine> =
        client.get<List<LyricLine>?>("/api/v1/tracks/lyrics", "am_id" to amId).orEmpty()

    // MARK: Likes

    // GET /api/v1/likes/status?am_ids=…: which of these songs you've liked (up to 100 at a time).
    suspend fun likeStatus(amIds: List<String>): Map<String, Boolean> =
        client.get<Map<String, Boolean>?>("/api/v1/likes/status", "am_ids" to amIds.joinToString(",")).orEmpty()

    // PUT /api/v1/likes/{id}
    suspend fun like(amId: String) = client.call("PUT", "/api/v1/likes/$amId")

    // DELETE /api/v1/likes/{id}
    suspend fun unlike(amId: String) = client.call("DELETE", "/api/v1/likes/$amId")

    // MARK: Playlists

    // GET /api/v1/playlists[?contains_am_id=…]: yours and the ones you joined (Liked songs too).
    // With `containsAmId`, each says whether that song is in it.
    suspend fun playlists(containsAmId: String? = null): List<Playlist> {
        val query = listOfNotNull(containsAmId?.let { "contains_am_id" to it })
        return client.get(query = query, path = "/api/v1/playlists", reply = nullableList(Playlist.serializer())).orEmpty()
    }

    // GET /api/v1/playlists/{id}. A 404 (or 400) means it's gone or not yours to see.
    suspend fun playlist(id: String): Playlist = client.get(playlistPath(id))

    // GET /api/v1/playlists/{id}/tracks?limit=…&cursor=…: one page of its songs.
    suspend fun playlistSongs(id: String, cursor: String? = null, limit: Int = 100): PlaylistSongPage {
        val query = listOfNotNull("limit" to limit.toString(), cursor?.let { "cursor" to it })
        return client.get(query = query, path = playlistPath(id, "/tracks"), reply = PlaylistSongPage.serializer())
    }

    // Every song in a playlist, a page of 100 at a time (rezo-web does the same).
    suspend fun allPlaylistSongs(id: String): List<PlaylistSong> {
        val songs = mutableListOf<PlaylistSong>()
        var cursor: String? = null
        do {
            val page = playlistSongs(id, cursor)
            songs += page.tracks.orEmpty()
            cursor = page.nextCursor?.ifEmpty { null }
        } while (cursor != null)
        return songs
    }

    // GET /api/v1/playlists/{id}/members: the owner, then everyone who joined.
    suspend fun playlistMembers(id: String): PlaylistMembers = client.get(playlistPath(id, "/members"))

    // POST /api/v1/playlists: a new playlist. A 409 means you've reached the limit.
    suspend fun createPlaylist(title: String, description: String = ""): Playlist =
        client.post("/api/v1/playlists", NewPlaylistRequest(title, description))

    // PATCH /api/v1/playlists/{id}: a new name and/or description (null leaves it as it is).
    suspend fun updatePlaylist(id: String, title: String?, description: String?): Playlist =
        client.patch(playlistPath(id), PlaylistChangeRequest(title, description))

    // DELETE /api/v1/playlists/{id}: deletes your playlist.
    suspend fun deletePlaylist(id: String) = client.call("DELETE", playlistPath(id))

    // POST /api/v1/playlists/{id}/leave: leaves someone else's playlist.
    suspend fun leavePlaylist(id: String) = client.call("POST", playlistPath(id, "/leave"))

    // POST /api/v1/playlists/{id}/invite: turns the invite link on, or makes a new one.
    suspend fun createInvite(id: String): InviteResult =
        client.send("POST", playlistPath(id, "/invite"), InviteResult.serializer())

    // POST /api/v1/playlists/join: joins someone's shared playlist with its invite code. Safe if
    // you're already in it. 404 or 400: no playlist has that code (any more); 409: it's full.
    suspend fun joinPlaylist(inviteCode: String): JoinedPlaylist =
        client.post("/api/v1/playlists/join", JoinRequest(inviteCode))

    // DELETE /api/v1/playlists/{id}/invite: turns the invite link off.
    suspend fun deleteInvite(id: String) = client.call("DELETE", playlistPath(id, "/invite"))

    // DELETE /api/v1/playlists/{id}/members/{userId}: takes someone out of your playlist.
    suspend fun removeMember(id: String, userId: String) = client.call("DELETE", playlistPath(id, "/members/$userId"))

    // POST /api/v1/playlists/{id}/tracks: adds songs to the end.
    suspend fun addPlaylistSongs(id: String, amIds: List<String>): AddSongsResult =
        client.post(playlistPath(id, "/tracks"), AddSongsRequest(amIds))

    // DELETE /api/v1/playlists/{id}/tracks/{amId}
    suspend fun removePlaylistSong(id: String, amId: String) = client.call("DELETE", playlistPath(id, "/tracks/$amId"))

    // POST /api/v1/playlists/{id}/tracks/{amId}/move: puts the song after `afterAmId` (null: top).
    suspend fun movePlaylistSong(id: String, amId: String, afterAmId: String?) =
        client.call("POST", playlistPath(id, "/tracks/$amId/move"), MoveSongRequest(afterAmId), MoveSongRequest.serializer())

    private fun playlistPath(id: String, rest: String = ""): String = "/api/v1/playlists/$id$rest"

    // A list the server may send as null.
    private fun <T> nullableList(item: KSerializer<T>) = ListSerializer(item).nullable
}
