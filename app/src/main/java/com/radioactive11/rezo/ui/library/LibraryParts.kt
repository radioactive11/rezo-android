package com.radioactive11.rezo.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.library.LibraryItem
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing

// The pieces Library's grid and list are made of (handoff 38b). The playlist page and the sheets
// use some of them too (faces, the mosaic, the Liked songs tile).

// Someone's photo, or their initials on a colour picked from their id, in a ring the colour of
// what's behind it (so overlapping faces stay apart).
@Composable
fun Face(person: PlaylistPerson, size: Dp, modifier: Modifier = Modifier, ring: Color = Palette.black) {
    Box(
        modifier = modifier
            .size(size + 4.dp)
            .background(ring, CircleShape)
            .padding(2.dp)
            .clip(CircleShape)
            .background(faceColour(person.id)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = person.initials.take(2),
            color = Color.White,
            fontSize = (size.value * 0.4f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (!person.imageUrl.isNullOrEmpty()) {
            Artwork(
                url = person.imageUrl,
                contentDescription = null,
                shape = ArtworkShape.Circle,
                placeholderColor = Color.Transparent,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// The same colour for the same person, every time (the iPhone app's Face.hue).
private fun faceColour(id: String): Color {
    var hue = 0
    for (char in id) hue = (hue * 31 + char.code) % 360
    return Color.hsl(hue.toFloat(), 0.42f, 0.42f)
}

// Faces overlapping by a third, owner first (and on top, so their initials stay whole): up to
// [max], then a "+n" bubble.
@Composable
fun FaceStack(
    people: List<PlaylistPerson>,
    size: Dp,
    modifier: Modifier = Modifier,
    max: Int = 3,
    ring: Color = Palette.black,
) {
    val more = people.size - max
    // Each face is 4dp wider than `size` with its ring; they overlap by a third of `size`.
    val overlap = -(size * 0.32f) - 4.dp
    Row(modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(overlap)) {
        people.take(max).forEachIndexed { index, person -> Face(person, size, Modifier.zIndex((max - index).toFloat()), ring = ring) }
        if (more > 0) {
            Box(
                Modifier
                    .heightIn(min = size + 4.dp)
                    .widthIn(min = size + 4.dp)
                    .background(ring, CircleShape)
                    .padding(2.dp)
                    .background(Palette.gray700, CircleShape)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("+$more", color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * A playlist's covers: the first four as a 2×2 mosaic, else the first one, else a note on grey.
 * Give it a size (it fills it).
 */
@Composable
fun PlaylistMosaic(covers: List<String>, modifier: Modifier = Modifier, radius: Dp = Radius.lg) {
    val shape = RoundedCornerShape(radius)
    when {
        covers.size >= 4 -> Column(modifier.clip(shape)) {
            for (row in 0..1) {
                Row(Modifier.weight(1f)) {
                    for (column in 0..1) {
                        Artwork(
                            url = covers[row * 2 + column],
                            contentDescription = null,
                            shape = ArtworkShape.Square,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
            }
        }
        covers.isNotEmpty() -> Artwork(covers.first(), null, modifier, shape = shape)
        else -> BoxWithConstraints(modifier.clip(shape).background(Palette.gray850), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = Palette.gray500,
                modifier = Modifier.size(maxWidth * 0.3f),
            )
        }
    }
}

// The two colours of Liked songs' tile (oklch(.62 .2 35) → oklch(.42 .16 10) in the handoff).
private val LikedTop = Color(0xFFE8572E)
private val LikedBottom = Color(0xFF9E2340)

// Liked songs' tile: a warm gradient with a white heart.
@Composable
fun LikedArt(modifier: Modifier = Modifier, radius: Dp = Radius.lg) {
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(LikedTop, LikedBottom))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_favorite_filled),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(maxWidth * 0.42f),
        )
    }
}

// An item's art: the Liked songs gradient, a playlist's mosaic, or an artist's photo in a circle.
@Composable
fun LibraryArt(item: LibraryItem, modifier: Modifier = Modifier, radius: Dp = Radius.md) {
    when (item.kind) {
        LibraryItem.Kind.LIKED -> LikedArt(modifier, radius)
        LibraryItem.Kind.PLAYLIST -> PlaylistMosaic(item.covers, modifier, radius)
        LibraryItem.Kind.ARTIST -> Artwork(
            url = item.covers.firstOrNull(),
            contentDescription = null,
            shape = ArtworkShape.Circle,
            fallbackIcon = R.drawable.ic_person,
            modifier = modifier,
        )
    }
}

// The dark see-through capsule the grid puts the faces and the pin on, so they show on any cover.
private val BadgeShape = CircleShape
private val BadgeColour = Color.Black.copy(alpha = 0.55f)

/**
 * The grid: a square cover with the people on it (shared playlists) and a pin badge, then the name
 * and a line under it. Artists are round, with their name centred. One element for TalkBack.
 */
@Composable
fun LibraryTile(
    item: LibraryItem,
    text: LibraryItemText,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val centred = item.kind == LibraryItem.Kind.ARTIST
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .clearAndSetSemantics {
                contentDescription = text.spoken
                role = Role.Button
            },
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            LibraryArt(item, Modifier.matchParentSize(), radius = Radius.lg)
            if (item.isShared && item.people.isNotEmpty()) {
                FaceStack(
                    people = item.people,
                    size = 22.dp,
                    ring = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(Spacing.s4)
                        .background(BadgeColour, BadgeShape)
                        .padding(3.dp),
                )
            }
            if (item.pinned) PinBadge(Modifier.align(Alignment.TopEnd).padding(Spacing.s4))
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(top = Spacing.s4),
        )
        Text(
            text = text.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(top = Spacing.s1, bottom = Spacing.s2),
        )
    }
}

@Composable
private fun PinBadge(modifier: Modifier = Modifier) {
    Box(modifier.background(BadgeColour, BadgeShape).padding(horizontal = 6.dp, vertical = 4.dp)) {
        Icon(
            painterResource(R.drawable.ic_push_pin_filled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp),
        )
    }
}

/**
 * The list: art, the name, and a line led by small icons (pinned, then shared or private); faces on
 * the right of shared playlists.
 */
@Composable
fun LibraryRow(
    item: LibraryItem,
    text: LibraryItemText,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .clearAndSetSemantics {
                contentDescription = text.spoken
                role = Role.Button
            }
            .padding(horizontal = Spacing.screenEdge, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LibraryArt(item, Modifier.size(56.dp), radius = Radius.md)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LibraryFlags(item)
                Text(
                    text = text.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (item.isShared && item.people.size > 1) FaceStack(item.people, size = 24.dp)
    }
}

// Small icons before a row's subtitle: pinned, then shared (people) or private (lock).
@Composable
private fun LibraryFlags(item: LibraryItem) {
    val small = Modifier.size(14.dp)
    if (item.pinned) {
        Icon(painterResource(R.drawable.ic_push_pin_filled), null, small, tint = MaterialTheme.colorScheme.primary)
    }
    if (item.isShared) {
        Icon(painterResource(R.drawable.ic_group), null, small, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    } else if (item.kind == LibraryItem.Kind.PLAYLIST) {
        Icon(painterResource(R.drawable.ic_lock), null, small, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// The round "show everything" chip that clears Library's filter (white: it's the "on" state).
@Composable
fun ClearFilterChip(onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.White)
            .combinedClickable(onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_close), null, tint = Palette.black, modifier = Modifier.size(18.dp))
    }
}

// A filled red minus in a circle, for taking a song out in edit mode (white minus on red).
@Composable
fun RemoveBadge(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.5f).background(Color.White, CircleShape))
        Icon(
            painterResource(R.drawable.ic_do_not_disturb_on_filled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(size),
        )
    }
}
