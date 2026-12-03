package com.radioactive11.rezo.ui.library

import android.content.res.Resources
import android.icu.text.ListFormatter
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.model.PlaylistPerson
import java.time.Instant
import kotlin.math.roundToInt

// The words Library and the playlist page put together from data: tile subtitles, what TalkBack
// reads, "Made by…", "16 songs · 56 min". Same rules as the iPhone app.

// "You", else their name, else "Someone".
fun Resources.personName(person: PlaylistPerson): String =
    person.displayName(getString(R.string.engine_person_you), getString(R.string.engine_person_someone))

// What a tile or row shows under the name, and what TalkBack reads for it.
data class LibraryItemText(val subtitle: String, val spoken: String)

@Composable
@ReadOnlyComposable
fun libraryItemText(item: LibraryItem): LibraryItemText = LocalResources.current.libraryItemText(item)

// "128 songs", "Playlist · You", "You, Priya, Jonah", "You, Priya +3", "Artist". TalkBack: "Late
// nights, collaborative playlist with Priya and Jonah, pinned".
fun Resources.libraryItemText(item: LibraryItem): LibraryItemText {
    val names = item.people.map { personName(it) }
    val subtitle = when (item.kind) {
        LibraryItem.Kind.LIKED -> songCount(item.playlist?.trackCount ?: 0)
        LibraryItem.Kind.ARTIST -> getString(R.string.library_kind_artist)
        LibraryItem.Kind.PLAYLIST -> when {
            item.isShared && names.size > 3 ->
                getString(R.string.library_people_more, names.take(2).joinToString(", "), names.size - 2)
            item.isShared && names.size > 1 -> names.joinToString(", ")
            else -> getString(R.string.library_playlist_by, item.playlist?.owner?.let { personName(it) } ?: getString(R.string.engine_person_you))
        }
    }
    val kind = when (item.kind) {
        LibraryItem.Kind.LIKED -> getString(R.string.library_spoken_liked, subtitle)
        LibraryItem.Kind.ARTIST -> getString(R.string.library_spoken_artist)
        LibraryItem.Kind.PLAYLIST -> {
            val others = item.people.filter { !it.isYou }.map { personName(it) }
            when {
                item.isShared && others.isEmpty() -> getString(R.string.library_spoken_shared)
                item.isShared -> getString(R.string.library_spoken_shared_with, ListFormatter.getInstance().format(others))
                else -> getString(
                    R.string.library_spoken_playlist_by,
                    item.playlist?.owner?.let { personName(it) } ?: getString(R.string.engine_person_you),
                )
            }
        }
    }
    val parts = listOfNotNull(item.name, kind, getString(R.string.library_spoken_pinned).takeIf { item.pinned })
    return LibraryItemText(subtitle, parts.joinToString(", "))
}

fun Resources.songCount(count: Int): String = getQuantityString(R.plurals.library_songs, count, count)

// "You", "You & Priya", "You, Priya & Kabir", "You, Priya & 3 others".
fun Resources.madeBy(people: List<PlaylistPerson>): String {
    val names = people.map { personName(it) }
    return when (names.size) {
        0 -> ""
        1 -> names[0]
        2 -> getString(R.string.playlist_made_by_two, names[0], names[1])
        3 -> getString(R.string.playlist_made_by_three, names[0], names[1], names[2])
        else -> getQuantityString(R.plurals.playlist_made_by_many, names.size - 2, names[0], names[1], names.size - 2)
    }
}

// "16 songs · 56 min", "1 hr 4 min" once it passes an hour, or "No songs yet". The length only
// once the songs have loaded and some have one.
fun Resources.playlistStats(count: Int, totalMillis: Long, songsLoaded: Boolean): String {
    if (count <= 0) return getString(R.string.playlist_no_songs_yet)
    val songs = songCount(count)
    if (!songsLoaded || totalMillis <= 0) return songs
    val minutes = (totalMillis / 60_000.0).roundToInt()
    val length = if (minutes >= 60) {
        getString(R.string.playlist_length_hours, minutes / 60, minutes % 60)
    } else {
        getString(R.string.playlist_length_minutes, minutes)
    }
    return getString(R.string.playlist_joined, songs, length)
}

// When a song was added, in the phone's language: "Today", "Yesterday", "3 days ago", then the
// date ("Mar 3", with the year when it isn't this one).
fun addedWhen(added: Instant, now: Long = System.currentTimeMillis()): String {
    val time = added.toEpochMilli().coerceAtMost(now)
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString()
}
