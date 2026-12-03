package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * One song in a list: Home's chart, an artist's Popular songs, an album's or a playlist's songs,
 * search results, the queue.
 *
 * Left to right: an optional [number] (a chart rank or track number), the cover (unless
 * [showArtwork] is false, as on an album page), the [title] over the [subtitle] ("Artist · 2.4M
 * plays"), then the [trailing] slot (usually [MoreButton], or a duration and a [MoreButton]).
 *
 * The song that's on ([isCurrent]) has an orange title and number. While it plays ([isPlaying]),
 * moving bars sit over its cover, or in place of its number when there's no cover.
 *
 * [onLongClick] opens the song's menu (the iPhone app's long-press context menu). [showDivider]
 * draws a hairline under the text, for lists that use them.
 */
@Composable
fun TrackRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
    showArtwork: Boolean = true,
    number: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    showDivider: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val nowPlaying = stringResource(R.string.components_now_playing)
    val accent = MaterialTheme.colorScheme.primary
    val playingHere = isCurrent && isPlaying
    // Material's list heights: one line without a cover (an album's songs) is 56dp, the rest 64dp.
    val minHeight = if (showArtwork || !subtitle.isNullOrEmpty()) 64.dp else 56.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
            )
            .semantics(mergeDescendants = true) {
                if (isCurrent) stateDescription = nowPlaying
            }
            .alpha(if (enabled) 1f else 0.38f)
            .padding(start = Spacing.screenEdge, end = if (trailing != null) Spacing.s4 else Spacing.screenEdge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        if (number != null) {
            Box(Modifier.widthIn(min = 24.dp), contentAlignment = Alignment.Center) {
                if (playingHere && !showArtwork) {
                    PlayingIndicator(isPlaying = true)
                } else {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }

        if (showArtwork) {
            Box(Modifier.size(Sizes.rowArtwork)) {
                Artwork(url = artworkUrl, contentDescription = null, modifier = Modifier.matchParentSize())
                if (playingHere) {
                    Box(
                        Modifier.matchParentSize().background(Palette.artworkVeil, ArtworkShape.Rounded),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayingIndicator(isPlaying = true, color = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else if (number == null && playingHere) {
            // No number and no cover: the bars still need a place.
            PlayingIndicator(isPlaying = true)
        }

        Column(Modifier.weight(1f)) {
            Column(
                Modifier.heightIn(min = minHeight).padding(vertical = Spacing.s4),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showDivider) HorizontalDivider(thickness = 0.5.dp)
        }

        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

// A song's length in a row's trailing slot ("3:28"), with even-width digits so a column of them
// lines up. Format it with [formatDuration].
@Composable
fun DurationText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun TrackRowPreview() {
    PreviewSurface {
        TrackRow("Glass Hours", "Nova Reyes · 2.1M plays", {}, artworkUrl = "https://example.com/1.jpg", number = 4,
            showDivider = true, trailing = { MoreButton({}) })
        TrackRow("Saltwater Letters", "Okomi", {}, artworkUrl = "https://example.com/2.jpg", number = 5,
            isCurrent = true, isPlaying = true, showDivider = true, trailing = { MoreButton({}) })
        TrackRow("Low Tide", null, {}, showArtwork = false, number = 2, isCurrent = true, isPlaying = true,
            trailing = { DurationText("3:28"); MoreButton({}) })
        TrackRow("A song that can't play right now", "Unavailable", {}, artworkUrl = null, enabled = false)
    }
}
