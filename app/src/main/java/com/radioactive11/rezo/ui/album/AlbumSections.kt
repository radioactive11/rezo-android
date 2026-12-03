package com.radioactive11.rezo.ui.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.artist.CoverTileSkeleton
import com.radioactive11.rezo.ui.artist.PlayingNow
import com.radioactive11.rezo.ui.artist.kindAndYear
import com.radioactive11.rezo.ui.components.CoverTile
import com.radioactive11.rezo.ui.components.DurationText
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.formatDuration
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

// The album page's parts below the cover and its buttons, each adding its own items to the list.

// The songs as rows: number (moving bars while it plays), title, length and a heart, with a
// hairline under each but the last. The one that's on turns orange. Albums on more than one disc
// get a "DISC 2" heading before each disc.
internal fun LazyListScope.trackList(
    state: AlbumState,
    playing: PlayingNow,
    liked: Set<String>,
    actions: AlbumActions,
) {
    val entries = state.entries
    val multiDisc = state.isMultiDisc
    val albumArtist = state.album.valueOrNull?.artistName
    entries.forEachIndexed { index, entry ->
        if (multiDisc && (index == 0 || entries[index - 1].disc != entry.disc)) {
            item(key = "disc-${entry.disc}", contentType = "disc") { DiscHeading(entry.disc) }
        }
        val last = index == entries.lastIndex || (multiDisc && entries[index + 1].disc != entry.disc)
        item(key = entry.key, contentType = "song") {
            SongRow(
                entry = entry,
                // Songs credited to someone else (a guest, a compilation) show their artist.
                byline = entry.track.artist.takeIf { it != albumArtist },
                isCurrent = entry.track.id == playing.trackId,
                isPlaying = playing.isPlaying,
                liked = entry.track.id in liked,
                divider = !last,
                onPlay = { actions.onPlayTrack(index) },
                actions = actions,
            )
        }
    }
}

@Composable
private fun DiscHeading(disc: Int) {
    Text(
        text = stringResource(R.string.album_disc, disc).uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.05.em),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.s6, bottom = Spacing.s3)
            .semantics { heading() },
    )
}

@Composable
private fun SongRow(
    entry: AlbumEntry,
    byline: String?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    liked: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    actions: AlbumActions,
) {
    val haptics = rememberHaptics()
    val track = entry.track
    val menu = actions.onTrackMenu
    TrackRow(
        title = track.title,
        subtitle = byline,
        showArtwork = false,
        number = entry.number,
        isCurrent = isCurrent,
        isPlaying = isPlaying,
        showDivider = divider,
        onClick = {
            haptics.tap()
            onPlay()
        },
        onLongClick = menu?.let { { it(track) } },
        trailing = {
            track.durationSec?.let { DurationText(formatDuration((it * 1000).roundToInt().toLong())) }
            IconButton(
                onClick = {
                    haptics.toggle(on = !liked)
                    actions.onToggleLike(track)
                },
            ) {
                Icon(
                    painter = painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                    contentDescription = stringResource(if (liked) R.string.album_unlike else R.string.album_like),
                    tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            menu?.let { MoreButton(onClick = { it(track) }) }
        },
    )
}

// "7 November 2025", "11 songs, 41 minutes", "℗ 2025 Harbour Records": each line when known.
@Composable
internal fun ReleaseInfo(state: AlbumState) {
    val count = state.entries.size
    val seconds = state.tracks.sumOf { it.durationSec ?: 0.0 }
    val songs = if (count > 0) {
        val songCount = pluralStringResource(R.plurals.album_song_count, count, count)
        if (seconds > 0) stringResource(R.string.album_songs_and_length, songCount, lengthInWords(seconds)) else songCount
    } else {
        null
    }
    val label = state.label?.let { label ->
        state.year?.let { stringResource(R.string.album_label_with_year, it, label) } ?: stringResource(R.string.album_label, label)
    }
    val lines = listOfNotNull(state.releaseDate?.let(::releaseDate), songs, label)
    if (lines.isEmpty()) return
    Column(
        modifier = Modifier.padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = 18.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// "2024-08-23" → "23 August 2024" (in the phone's language and order); a bare "2024" stays as it is.
private fun releaseDate(date: String): String = try {
    if (date.length == 10) LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) else date
} catch (_: DateTimeParseException) {
    date
}

// To the minute: 2460 → "41 minutes"; 3840 → "1 hour, 4 minutes".
@Composable
private fun lengthInWords(seconds: Double): String {
    val minutes = maxOf(1, (seconds / 60).roundToInt())
    val hours = minutes / 60
    val rest = minutes % 60
    val hoursText = pluralStringResource(R.plurals.album_hours, hours, hours)
    val minutesText = pluralStringResource(R.plurals.album_minutes, rest, rest)
    return when {
        hours == 0 -> minutesText
        rest == 0 -> hoursText
        else -> stringResource(R.string.album_hours_and_minutes, hoursText, minutesText)
    }
}

// More by the artist: their newest releases as covers in a shelf. The title opens them all.
internal fun LazyListScope.moreBySection(state: AlbumState, actions: AlbumActions) {
    if (state.artistId == null) return
    val moreBy = state.moreBy
    if (moreBy is Loadable.Failed || moreBy.valueOrNull?.isEmpty() == true) return
    item(key = "more-by-title", contentType = "title") {
        SectionHeader(
            title = state.artistName?.let { stringResource(R.string.album_more_by, it) } ?: stringResource(R.string.album_more_by_artist),
            onClick = actions.onOpenDiscography,
            modifier = Modifier.padding(top = Spacing.sectionGap),
        )
    }
    item(key = "more-by", contentType = "shelf") {
        Shelf {
            val releases = moreBy.valueOrNull
            if (releases == null) {
                items(3) { CoverTileSkeleton() }
            } else {
                items(releases, key = { it.id }) { release ->
                    CoverTile(
                        title = release.title,
                        subtitle = release.kindAndYear(),
                        artworkUrl = release.image,
                        onClick = { actions.onOpenRelease(release) },
                        onLongClick = actions.onReleaseMenu?.let { { it(release) } },
                        width = 150.dp,
                    )
                }
            }
        }
    }
}
