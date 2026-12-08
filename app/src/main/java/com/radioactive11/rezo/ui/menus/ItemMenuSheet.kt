package com.radioactive11.rezo.ui.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.library.LikedArt
import com.radioactive11.rezo.ui.library.PlaylistMosaic
import com.radioactive11.rezo.ui.library.RezoSheet
import com.radioactive11.rezo.ui.library.SheetRow
import com.radioactive11.rezo.ui.player.blurredArt
import com.radioactive11.rezo.ui.player.canBlur
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A long-press menu (handoff 11, 39b "Palette"), as an Android bottom sheet: a card for the item,
 * a row of its four most-used actions as icons, then the rest in groups. Every action closes the
 * sheet. Android has no lifted-preview menu like iOS's, so the preview is the sheet's header.
 */
@Composable
internal fun ItemMenuSheet(subject: MenuSubject, content: MenuContent, onDismiss: () -> Unit) {
    RezoSheet(onDismiss = onDismiss) { close ->
        val run: (MenuAction) -> Unit = { action ->
            action.run()
            close()
        }
        // A long menu (a playlist of yours) scrolls on a short phone held sideways.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MenuPreview(subject, Modifier.padding(horizontal = Spacing.s6))
            Palette(content.palette, run, Modifier.padding(start = Spacing.s6, end = Spacing.s6, top = Spacing.s6, bottom = Spacing.s4))
            content.groups.forEachIndexed { index, group ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.s2))
                group.forEach { action -> MenuRow(action, onClick = { run(action) }) }
            }
        }
    }
}

// The four icons, each with its short label under it. "On" (a liked song) is orange.
@Composable
private fun Palette(actions: List<MenuAction>, run: (MenuAction) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        actions.forEach { action ->
            val colour = if (action.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 76.dp)
                    .clip(RoundedCornerShape(Radius.lg))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(role = Role.Button) { run(action) }
                    .padding(horizontal = Spacing.s2, vertical = Spacing.s5),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(painterResource(action.icon), contentDescription = null, tint = colour)
                Spacer(Modifier.height(Spacing.s3))
                // Never cut short: a second line if it needs one.
                Text(
                    action.short ?: action.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colour,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

// A row under the palette: icon, label, and a chevron when it opens another sheet.
@Composable
private fun MenuRow(action: MenuAction, onClick: () -> Unit) {
    val colour = when {
        action.destructive -> MaterialTheme.colorScheme.error
        action.on -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    SheetRow(
        label = action.label,
        labelColour = colour,
        leading = { Icon(painterResource(action.icon), contentDescription = null, tint = colour) },
        trailing = if (action.opensMore) {
            { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            null
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

// The card at the top: the art (round for artists, a mosaic for playlists), the title and a line
// under it. A lyric line shows the line itself over the song's colours, with the song under it.
@Composable
private fun MenuPreview(subject: MenuSubject, modifier: Modifier = Modifier) {
    if (subject is MenuSubject.Lyric) return LyricPreview(subject.line, modifier)
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Box(Modifier.size(56.dp)) { PreviewArt(subject, Modifier.matchParentSize()) }
        Column(Modifier.weight(1f)) {
            Text(
                previewTitle(subject),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                previewSubtitle(subject),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PreviewArt(subject: MenuSubject, fill: Modifier) {
    when (subject) {
        is MenuSubject.Song -> Artwork(subject.track.image, null, fill, pixels = 168)
        is MenuSubject.NowPlaying -> Artwork(subject.track.image, null, fill, pixels = 168)
        is MenuSubject.Queued -> Artwork(subject.item.track.image, null, fill, pixels = 168)
        is MenuSubject.Album -> Artwork(subject.album.image, null, fill, pixels = 168)
        is MenuSubject.Artist -> Artwork(
            subject.artist.image,
            null,
            fill,
            shape = ArtworkShape.Circle,
            pixels = 168,
            fallbackIcon = R.drawable.ic_person,
        )
        is MenuSubject.Playlist -> if (subject.playlist.isLiked) {
            LikedArt(fill, radius = Radius.md)
        } else {
            PlaylistMosaic(subject.playlist.coverImages, fill, radius = Radius.md)
        }
        is MenuSubject.Lyric -> Unit
    }
}

@Composable
private fun previewTitle(subject: MenuSubject): String = when (subject) {
    is MenuSubject.Song -> subject.track.title
    is MenuSubject.NowPlaying -> subject.track.title
    is MenuSubject.Queued -> subject.item.track.title
    is MenuSubject.Album -> subject.album.title
    is MenuSubject.Artist -> subject.artist.title
    is MenuSubject.Playlist ->
        if (subject.playlist.isLiked) stringResource(R.string.engine_liked_songs) else subject.playlist.title
    is MenuSubject.Lyric -> subject.line.text
}

@Composable
private fun previewSubtitle(subject: MenuSubject): String = when (subject) {
    is MenuSubject.Song -> subject.track.artist
    is MenuSubject.NowPlaying -> subject.track.artist
    is MenuSubject.Queued -> stringResource(
        if (subject.item.suggested) R.string.menu_autoplay else R.string.menu_queued,
        subject.item.track.artist,
    )
    is MenuSubject.Album -> subject.album.artist?.let { stringResource(R.string.menu_album_by, it) } ?: stringResource(R.string.menu_album)
    is MenuSubject.Artist -> stringResource(R.string.menu_artist)
    is MenuSubject.Playlist -> stringResource(R.string.menu_playlist)
    is MenuSubject.Lyric -> stringResource(R.string.menu_song_by, subject.line.track.title, subject.line.track.artist)
}

// The line big and bold over a blur of the cover (a darkened cover on phones that can't blur),
// then the cover, song and artist small.
@Composable
private fun LyricPreview(line: LyricMenuLine, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))) {
        Artwork(
            line.track.image,
            null,
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = 1.4f
                    scaleY = 1.4f
                    if (canBlur) renderEffect = blurredArt(radiusPx = 30.dp.toPx(), saturation = 1.6f)
                },
            shape = ArtworkShape.Square,
            pixels = 120,
        )
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (canBlur) 0.42f else 0.62f)))
        Column(Modifier.padding(horizontal = 18.dp, vertical = Spacing.s6)) {
            Text(
                line.text,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
                color = Palette.white,
            )
            Spacer(Modifier.height(Spacing.s5))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                Artwork(line.track.image, null, Modifier.size(22.dp), shape = ArtworkShape.rounded(Radius.art), pixels = 66)
                Text(
                    stringResource(R.string.menu_song_by, line.track.title, line.track.artist),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.white.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
