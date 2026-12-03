package com.radioactive11.rezo.ui.library

import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.PlaylistSong
import com.radioactive11.rezo.data.model.Track
import java.time.Duration
import java.time.Instant

// Made-up library and playlists for previews and screenshot tests (names from the handoff's
// prototypes). Links are fake: previews draw a gradient for each one.
object LibrarySamples {
    private fun cover(n: Int) = "https://example.com/cover$n.jpg"

    val you = PlaylistPerson(id = "u-you", firstName = "Maya", lastName = "Kapoor", isYou = true)
    val priya = PlaylistPerson(id = "u-priya", firstName = "Priya", lastName = "Shah", imageUrl = "https://example.com/priya.jpg")
    val jonah = PlaylistPerson(id = "u-jonah", firstName = "Jonah", lastName = "Reed")
    val sam = PlaylistPerson(id = "u-sam", firstName = "Sam", lastName = "Okafor", imageUrl = "https://example.com/sam.jpg")
    val dev = PlaylistPerson(id = "u-dev", firstName = "Dev", lastName = "Mehta")

    private val now: Instant = Instant.now()
    private fun ago(days: Long, hours: Long = 0): String = now.minus(Duration.ofDays(days).plusHours(hours)).toString()

    private fun playlist(
        id: String,
        title: String,
        covers: List<String>,
        count: Int,
        owner: PlaylistPerson = you,
        members: Int = 0,
        invite: String? = null,
        updatedDaysAgo: Long = 1,
        kind: String = "user",
        description: String? = null,
    ) = Playlist(
        id = id,
        kind = kind,
        title = title,
        description = description,
        role = if (owner.isYou) "owner" else "member",
        owner = owner,
        memberCount = members,
        inviteCode = invite,
        trackCount = count,
        coverImages = covers,
        createdAt = ago(updatedDaysAgo + 30),
        updatedAt = ago(updatedDaysAgo),
    )

    val liked = playlist("liked", "Liked songs", (1..4).map(::cover), 128, kind = "liked", updatedDaysAgo = 0)
    val lateNights = playlist(
        "late", "Late nights", (5..8).map(::cover), 42, members = 2, invite = "k3j9x2",
        description = "Soft synths and slow drums for the drive home. Add anything that sounds like 2am.",
    )
    val roadTrip = playlist("road", "Road trip ’26", listOf(cover(9)), 87, members = 4, invite = "r0ad26", updatedDaysAgo = 2)
    val sundayReset = playlist("sunday", "Sunday reset", (10..13).map(::cover), 24, owner = priya, members = 2, updatedDaysAgo = 3)
    val deepFocus = playlist("focus", "Deep focus", (14..17).map(::cover), 55, updatedDaysAgo = 5)
    val gym = playlist("gym", "Gym, but loud", listOf(cover(18)), 31, updatedDaysAgo = 6)
    val brandNew = playlist("new", "Saturday kitchen", emptyList(), 0, updatedDaysAgo = 0)

    val okomi = Artist(amId = "a-okomi", title = "Okomi", image = "https://example.com/okomi.jpg")
    val novaReyes = Artist(amId = "a-nova", title = "Nova Reyes", image = "https://example.com/nova.jpg")

    private fun item(p: Playlist, order: Int, pinned: Boolean = false, people: List<PlaylistPerson> = emptyList()) = LibraryItem(
        id = LibraryItem.id(p),
        kind = if (p.isLiked) LibraryItem.Kind.LIKED else LibraryItem.Kind.PLAYLIST,
        name = p.title,
        covers = p.coverImages,
        playlist = p,
        artist = null,
        people = if (p.isShared) people.ifEmpty { listOf(p.owner) } else emptyList(),
        pinned = pinned,
        order = order,
        creator = p.owner.firstName ?: "",
    )

    private fun item(a: Artist, order: Int) = LibraryItem(
        id = LibraryItem.id(a),
        kind = LibraryItem.Kind.ARTIST,
        name = a.title,
        covers = listOfNotNull(a.image),
        playlist = null,
        artist = a,
        people = emptyList(),
        pinned = false,
        order = order,
        creator = a.title,
    )

    // Pinned first, then most recently changed, then artists: as LibraryStore.items sorts them.
    val items: List<LibraryItem> = listOf(
        item(liked, 0, pinned = true),
        item(lateNights, 1, pinned = true, people = listOf(you, priya, jonah)),
        item(roadTrip, 2, people = listOf(you, priya, jonah, sam, dev)),
        item(sundayReset, 3, people = listOf(priya, you, sam)),
        item(deepFocus, 4),
        item(gym, 5),
        item(okomi, 0),
        item(novaReyes, 1),
    )

    // MARK: - A playlist's songs

    private val songNames = listOf(
        "Glass Hours" to "Nova Reyes", "Saltwater Letters" to "Okomi", "Paper Moons" to "Juno Vale",
        "Static Bloom" to "Okomi", "Big Weather" to "Della Mars", "Crowded Days" to "Follow Theory",
        "Tatami" to "ALIA", "Mirrorball" to "Heirloom Kids", "Low Signal (ft. Kade)" to "Ash Moreno",
        "Spring in Tucson (with Ray Cole)" to "Lee Fenwick",
    )

    fun songs(count: Int = songNames.size, addedBy: List<PlaylistPerson?> = listOf(null)): List<PlaylistSong> =
        songNames.take(count).mapIndexed { i, (name, artist) ->
            PlaylistSong(
                amId = "s$i",
                albumId = "al$i",
                artistId = "ar$i",
                name = name,
                artistName = artist,
                albumName = name,
                image = cover(30 + i),
                durationMs = 170_000 + i * 13_000,
                addedBy = addedBy[i % addedBy.size],
                addedAt = ago(i.toLong() * 3, hours = 2),
            )
        }

    val suggestions: List<Track> = listOf(
        "Morning Static" to "Neon Weather", "Kettle On" to "Okomi", "Window Seat" to "Luz Arena", "Soft Focus" to "Sable",
    ).mapIndexed { i, (title, artist) -> Track(id = "r$i", title = title, artist = artist, image = cover(60 + i)) }
}

// A playlist's page in each state, for previews and screenshot tests.
object PlaylistSamples {
    private val songs = LibrarySamples.songs()

    // Your shared playlist, with Recommended under it.
    val loaded = PlaylistUiState(
        phase = PlaylistPhase.LOADED,
        title = LibrarySamples.lateNights.title,
        playlist = LibrarySamples.lateNights,
        members = com.radioactive11.rezo.data.model.PlaylistMembers(LibrarySamples.you, listOf(LibrarySamples.priya, LibrarySamples.jonah)),
        songs = LibrarySamples.songs(addedBy = listOf(LibrarySamples.you, LibrarySamples.priya, LibrarySamples.jonah)),
        songsLoaded = true,
        suggestions = LibrarySamples.suggestions,
    ).let { it.copy(view = it.songs) }

    // The same, being edited.
    val editing = loaded.copy(
        editing = true,
        draft = PlaylistDraft(loaded.playlist!!.title, loaded.playlist.description.orEmpty(), inviteLink = true),
    )

    // Just made: no songs yet, so Suggested songs from the charts.
    val empty = PlaylistUiState(
        phase = PlaylistPhase.LOADED,
        title = LibrarySamples.brandNew.title,
        playlist = LibrarySamples.brandNew,
        songsLoaded = true,
        suggestions = LibrarySamples.suggestions,
    )

    // Priya's playlist, which you joined.
    val member = PlaylistUiState(
        phase = PlaylistPhase.LOADED,
        title = LibrarySamples.sundayReset.title,
        playlist = LibrarySamples.sundayReset,
        members = com.radioactive11.rezo.data.model.PlaylistMembers(LibrarySamples.priya, listOf(LibrarySamples.you, LibrarySamples.sam)),
        songs = LibrarySamples.songs(6, addedBy = listOf(LibrarySamples.priya, LibrarySamples.you, LibrarySamples.sam)),
        songsLoaded = true,
        sort = PlaylistSort.RECENT,
        suggestions = LibrarySamples.suggestions.reversed(),
    ).let { it.copy(view = it.songs) }

    // Liked songs: newest first, no made-by line, no Recommended.
    val liked = PlaylistUiState(
        phase = PlaylistPhase.LOADED,
        title = "Liked songs",
        playlist = LibrarySamples.liked,
        songs = songs,
        songsLoaded = true,
        sort = PlaylistSort.RECENT,
    ).let { it.copy(view = it.songs) }
}
