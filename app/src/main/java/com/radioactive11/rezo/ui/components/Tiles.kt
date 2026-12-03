package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A square cover with its title and a line under it: an album, single, EP or playlist in a
 * [Shelf] (Discography, More by, search results) or a grid (Library, an artist's full discography).
 *
 * [width] is the tile's width in a shelf; pass null in a grid so it fills its column.
 * [isCurrent] / [isPlaying] mark the release that's on, like [TrackRow].
 */
@Composable
fun CoverTile(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = Sizes.shelfCover,
    shape: Shape = RoundedCornerShape(Radius.tile),
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val nowPlaying = stringResource(R.string.components_now_playing)
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(Radius.md))
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = true) { if (isCurrent) stateDescription = nowPlaying },
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Artwork(
                url = artworkUrl,
                contentDescription = null,
                shape = shape,
                fallbackIcon = R.drawable.ic_album,
                modifier = Modifier.matchParentSize(),
            )
            if (isCurrent && isPlaying) {
                Box(
                    Modifier.matchParentSize().background(Palette.artworkVeil, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingIndicator(isPlaying = true, color = Color.White, modifier = Modifier.size(24.dp))
                }
            }
        }
        Column(Modifier.padding(bottom = Spacing.s2)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * An artist's round portrait with their name under it: Home's "Your artists", an artist page's
 * "Fans also like", artist search results.
 *
 * [selected] draws an orange ring (Home filters its chart to the selected artist).
 * [hasNewRelease] adds an orange dot (a release in the last 7 days).
 */
@Composable
fun ArtistTile(
    name: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.artistPortrait,
    selected: Boolean = false,
    hasNewRelease: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val states = listOfNotNull(
        stringResource(R.string.components_selected).takeIf { selected },
        stringResource(R.string.components_new_release).takeIf { hasNewRelease },
    ).joinToString()
    Column(
        modifier = modifier
            .width(size)
            .clip(RoundedCornerShape(Radius.md))
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = true) { if (states.isNotEmpty()) stateDescription = states },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Box(Modifier.size(size)) {
            // A 2dp ring with a 3dp gap inside it, orange when selected.
            Artwork(
                url = imageUrl,
                contentDescription = null,
                shape = ArtworkShape.Circle,
                fallbackIcon = R.drawable.ic_person,
                modifier = Modifier
                    .matchParentSize()
                    .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                    .padding(5.dp),
            )
            if (hasNewRelease) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = size * 0.04f, end = size * 0.04f)
                        .size(13.dp)
                        .background(Palette.black, CircleShape)
                        .padding(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = Spacing.s2),
        )
    }
}

@Preview
@Composable
private fun TilesPreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.shelfGap)) {
            CoverTile("Saltwater Letters", "Album · 2025", "https://example.com/a.jpg", {})
            CoverTile("Low Tide", "Single · 2024", "https://example.com/b.jpg", {}, isCurrent = true, isPlaying = true)
        }
        Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s6)) {
            ArtistTile("Okomi", "https://example.com/o.jpg", {}, size = 76.dp, selected = true, hasNewRelease = true)
            ArtistTile("Nova Reyes", "https://example.com/n.jpg", {}, size = 76.dp, hasNewRelease = true)
            ArtistTile("A very long artist name", null, {}, size = 76.dp)
        }
    }
}
