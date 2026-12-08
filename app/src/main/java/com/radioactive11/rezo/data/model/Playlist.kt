package com.radioactive11.rezo.data.model

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Playlists and likes from rezo-srv (/api/v1/playlists…, /likes…), as the iPhone app's
// Library/PlaylistAPI.swift describes them. A playlist is yours ("owner") or one you joined with
// its invite link ("member"). Liked songs is a playlist of its own (kind "liked"). The server has
// no public playlists, no listen-only roles, no pins and no downloads.

// GET /api/v1/playlists (one item), GET /api/v1/playlists/{id}.
@Serializable
data class Playlist(
    val id: String,
    // "user" or "liked".
    val kind: String,
    val title: String,
    val description: String? = null,
    // Your role in it: "owner" or "member".
    val role: String,
    val owner: PlaylistPerson,
    // People who joined (not counting the owner). 0 means it isn't shared.
    @SerialName("member_count") val memberCount: Int = 0,
    // The invite link's code. Only the owner gets it, and only while the link is on.
    @SerialName("invite_code") val inviteCode: String? = null,
    @SerialName("track_count") val trackCount: Int = 0,
    // The first four songs' covers, in the playlist's order.
    @SerialName("cover_images") val coverImages: List<String> = emptyList(),
    // Only with ?contains_am_id=…: whether that song is in it.
    @SerialName("contains_track") val containsTrack: Boolean? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
) {
    val isLiked: Boolean get() = kind == "liked"
    val isMine: Boolean get() = role == "owner"

    // Shared with other people, or open to them through the invite link.
    val isShared: Boolean get() = memberCount > 0 || inviteCode != null || role == "member"

    // The link people join with, while it's on.
    val inviteUrl: String? get() = inviteCode?.let(ShareLinks::invite)

    val updated: Instant get() = ServerDate.parse(updatedAt) ?: Instant.EPOCH
    val created: Instant get() = ServerDate.parse(createdAt) ?: Instant.EPOCH
}

// An owner, member or the person who added a song. `isYou` marks you.
@Serializable
data class PlaylistPerson(
    val id: String,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    // Their Clerk photo.
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("is_you") val isYou: Boolean = false,
    // Members only: when they joined.
    @SerialName("joined_at") val joinedAt: String? = null,
) {
    // "Priya Shah", or null with no name.
    val fullName: String?
        get() = listOfNotNull(firstName, lastName).filter { it.isNotEmpty() }
            .joinToString(" ").ifEmpty { null }

    // "PS" for Priya Shah; "?" with no name.
    val initials: String
        get() = listOfNotNull(firstName, lastName).mapNotNull { it.firstOrNull()?.toString() }
            .joinToString("").ifEmpty { "?" }.uppercase()

    // "You", else their name, else "Someone" (rezo-web's personName). The two words come from the
    // caller so they can be translated (see strings_engine.xml).
    fun displayName(you: String, someone: String): String = if (isYou) you else fullName ?: someone
}

// GET /api/v1/playlists/{id}/members: the owner, then everyone who joined (oldest first).
@Serializable
data class PlaylistMembers(
    val owner: PlaylistPerson,
    val members: List<PlaylistPerson> = emptyList(),
) {
    val everyone: List<PlaylistPerson> get() = listOf(owner) + members
}

// A song in a playlist (GET /api/v1/playlists/{id}/tracks, one item).
@Serializable
data class PlaylistSong(
    @SerialName("am_id") val amId: String,
    @SerialName("album_id") val albumId: String? = null,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("artist_ids") val artistIds: List<String>? = null,
    val name: String,
    @SerialName("artist_name") val artistName: String,
    @SerialName("album_name") val albumName: String? = null,
    val image: String,
    @SerialName("duration_ms") val durationMs: Int? = null,
    // Who added it. Missing in Liked songs, and when they deleted their account.
    @SerialName("added_by") val addedBy: PlaylistPerson? = null,
    @SerialName("added_at") val addedAt: String,
) {
    val added: Instant get() = ServerDate.parse(addedAt) ?: Instant.EPOCH

    val track: Track
        get() = Track(
            id = amId,
            title = name,
            artist = artistName,
            image = image,
            artistId = artistId ?: artistIds?.firstOrNull(),
            albumId = albumId,
            album = albumName.orNullIfEmpty(),
            durationSec = durationMs.toSeconds(),
        )

    companion object {
        // A song just added to a playlist, shown until the server's copy comes back.
        fun placeholder(track: Track): PlaylistSong = PlaylistSong(
            amId = track.id,
            albumId = track.albumId,
            artistId = track.artistId,
            name = track.title,
            artistName = track.artist,
            albumName = track.album,
            image = track.image,
            durationMs = track.durationSec?.let { (it * 1000).toInt() },
            addedAt = Instant.now().toString(),
        )
    }
}

// One page of a playlist's songs. `nextCursor` is missing on the last page.
@Serializable
data class PlaylistSongPage(
    val tracks: List<PlaylistSong>? = null,
    @SerialName("next_cursor") val nextCursor: String? = null,
)

// POST /api/v1/playlists/{id}/tracks.
@Serializable
data class AddSongsResult(
    val added: List<PlaylistSong>? = null,
    val skipped: List<Skipped>? = null,
) {
    @Serializable
    data class Skipped(
        @SerialName("am_id") val amId: String,
        // "already_added" or "not_found".
        val reason: String,
    )
}

// POST /api/v1/playlists/{id}/invite.
@Serializable
data class InviteResult(
    @SerialName("invite_code") val inviteCode: String,
)

// POST /api/v1/playlists/join: the playlist you're now in. Only what's needed to open it is read.
@Serializable
data class JoinedPlaylist(
    val id: String,
    val title: String? = null,
)

// Request bodies. The server turns away any key it doesn't know, so these carry only its own, and
// a null field is left out of the JSON rather than sent as null.
@Serializable
data class NewPlaylistRequest(
    val title: String,
    val description: String,
)

@Serializable
data class PlaylistChangeRequest(
    val title: String?,
    val description: String?,
)

@Serializable
data class AddSongsRequest(
    @SerialName("am_ids") val amIds: List<String>,
)

@Serializable
data class JoinRequest(
    @SerialName("invite_code") val inviteCode: String,
)

@Serializable
data class MoveSongRequest(
    // The song it goes after; null puts it at the top.
    @SerialName("after_am_id") val afterAmId: String?,
)

// The server's times: RFC 3339, with or without fractions of a second
// ("2026-10-26T07:00:00.123456Z").
object ServerDate {
    fun parse(text: String?): Instant? {
        if (text.isNullOrEmpty()) return null
        return try {
            OffsetDateTime.parse(text).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
