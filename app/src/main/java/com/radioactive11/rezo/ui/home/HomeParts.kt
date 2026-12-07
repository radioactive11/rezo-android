package com.radioactive11.rezo.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.catalog.Catalog
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.RankedSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.ArtistTile
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.GenreTile
import com.radioactive11.rezo.ui.components.MotionArtwork
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.TrackRowSkeleton
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing

// The pieces of Home (the iPhone app's HomeParts.swift): the artist rail, the "follow someone"
// card, the songs (three big cards, then rows), and the grey shapes shown while it loads.

// Round portraits in "Your artists" (76 in the design, ring included).
private val ArtistSize = 76.dp

// A top-3 card is as wide as the screen less 72dp, so the next one peeks in. On a wide screen
// (landscape, a tablet) it stops growing, so it stays card-shaped.
private val CardInset = 72.dp
private val CardMaxWidth = 420.dp
private val CardHeight = 300.dp

private fun cardWidth(available: Dp): Dp = (available - CardInset).coerceIn(200.dp, CardMaxWidth)

// "Your artists": a sideways rail of portraits. Tapping one shows their top songs below (an orange
// ring marks them); tapping them again goes back to Trending.
@Composable
internal fun ArtistRail(
    artists: List<Artist>,
    selectedId: String?,
    onSelect: (Artist) -> Unit,
    onLongClick: ((Artist) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Shelf(modifier = modifier, spacing = Spacing.s6) {
        items(artists, key = { it.amId }) { artist ->
            ArtistTile(
                name = artist.title,
                imageUrl = artist.image,
                onClick = { onSelect(artist) },
                size = ArtistSize,
                selected = artist.amId == selectedId,
                onLongClick = onLongClick?.let { { it(artist) } },
            )
        }
    }
}

// In place of "Your artists" for someone who follows no one yet.
@Composable
internal fun FollowSomeoneCard(onPickArtists: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge),
        shape = RoundedCornerShape(Radius.lg),
        colors = CardDefaults.cardColors(containerColor = Palette.surfaceCard),
        border = BorderStroke(1.dp, Palette.borderSubtle),
    ) {
        Column(Modifier.padding(Spacing.s8)) {
            Text(
                text = stringResource(R.string.home_follow_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.s2))
            Text(
                text = stringResource(R.string.home_follow_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.s6))
            Button(
                onClick = onPickArtists,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.white, contentColor = Palette.black),
            ) {
                Text(stringResource(R.string.home_pick_artists), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// The songs section's title ("Trending", or "Top songs" for a tapped artist), with a chip on the
// right that goes back to Trending while an artist is picked.
@Composable
internal fun SongsHeader(selectedArtist: Artist?, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.screenEdge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Text(
            text = stringResource(if (selectedArtist == null) R.string.home_trending else R.string.home_top_songs),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (selectedArtist != null) {
            ClearArtistChip(name = selectedArtist.title, onClick = onClear)
        }
    }
}

// "✕ Okomi": closes the artist's top songs. Like the app's filter chips (RezoFilterChip), but one
// line at most, so a long name ends in "…" instead of making the chip taller.
@Composable
private fun ClearArtistChip(name: String, onClick: () -> Unit) {
    val label = stringResource(R.string.home_close_artist, name)
    InputChip(
        selected = false,
        onClick = onClick,
        label = {
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = {
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(InputChipDefaults.IconSize))
        },
        modifier = Modifier.widthIn(max = 200.dp).semantics { contentDescription = label },
        shape = CircleShape,
        colors = InputChipDefaults.inputChipColors(
            containerColor = Palette.surfaceHover,
            labelColor = Color.White,
            leadingIconColor = Color.White,
        ),
        border = InputChipDefaults.inputChipBorder(enabled = true, selected = false, borderColor = Palette.borderSubtle),
    )
}

// The songs themselves: the top three as big cards you can swipe through, then rows down to #10.
// [onPlay] gets the song's place in [songs]. The song that's on is marked: a pause button (on a
// card) or an orange title and moving bars (in a row). [motion]: moving covers by album id, played
// on the cards; [motionPlaying] false holds them still (Now Playing is covering Home).
@Composable
internal fun SongList(
    songs: List<RankedSong>,
    nowPlayingId: String?,
    isPlaying: Boolean,
    onPlay: (Int) -> Unit,
    onLongClick: ((Track) -> Unit)?,
    modifier: Modifier = Modifier,
    motion: Map<String, Catalog.MotionCovers> = emptyMap(),
    motionPlaying: Boolean = true,
) {
    val cards = songs.take(HomeState.CARD_COUNT)
    val rows = songs.drop(HomeState.CARD_COUNT)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = cardWidth(maxWidth)
            Shelf(spacing = Spacing.s5) {
                itemsIndexed(cards, key = { _, song -> song.id }) { i, song ->
                    TrendCard(
                        song = song,
                        current = song.id == nowPlayingId,
                        isPlaying = isPlaying,
                        motion = song.track.albumId?.let(motion::get),
                        motionPlaying = motionPlaying,
                        onClick = { onPlay(i) },
                        onLongClick = onLongClick?.let { { it(song.track) } },
                        modifier = Modifier.width(width),
                    )
                }
            }
        }
        Column {
            rows.forEachIndexed { i, song ->
                TrackRow(
                    title = song.track.title,
                    subtitle = song.track.artist,
                    onClick = { onPlay(HomeState.CARD_COUNT + i) },
                    artworkUrl = song.track.image,
                    number = song.rank,
                    isCurrent = song.id == nowPlayingId,
                    isPlaying = isPlaying,
                    onLongClick = onLongClick?.let { { it(song.track) } },
                    showDivider = i < rows.lastIndex,
                )
            }
        }
    }
}

// The rank, large, in the card's top-left corner (88, heavy, tight).
private val RankStyle
    @Composable get() = MaterialTheme.typography.displayLarge.copy(
        fontSize = 88.sp,
        lineHeight = 88.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.07).em,
        shadow = Shadow(Color.Black.copy(alpha = 0.3f), Offset(0f, 8f), 48f),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )

// One of the top three: full-bleed cover (moving, when its album has a moving cover), its rank
// large in the corner, the title and artist at the bottom, and a play button. The button turns
// orange on the song that's on, with pause while it plays.
@Composable
private fun TrendCard(
    song: RankedSong,
    current: Boolean,
    isPlaying: Boolean,
    motion: Catalog.MotionCovers?,
    motionPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val playingHere = current && isPlaying
    val label = stringResource(
        if (playingHere) R.string.home_pause_song else R.string.home_play_song,
        song.rank,
        song.track.title,
        song.track.artist,
    )
    Box(
        modifier = modifier
            .height(CardHeight)
            .clip(RoundedCornerShape(Radius.hero))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        MotionArtwork(
            videoUrl = motion?.square,
            tallVideoUrl = motion?.tall,
            imageUrl = song.track.image,
            contentDescription = null,
            playing = motionPlaying,
            shape = ArtworkShape.Square,
            placeholderColor = Palette.gray850,
            modifier = Modifier.matchParentSize(),
        )
        // Darker towards the bottom, so the white text reads on any cover.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.3f to Color.Black.copy(alpha = 0.05f), 1f to Color.Black.copy(alpha = 0.8f))),
        )
        Text(
            text = song.rank.toString(),
            style = RankStyle,
            color = Color.White,
            modifier = Modifier.padding(start = 18.dp, top = 14.dp),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = Spacing.s6),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.track.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, letterSpacing = (-0.03).em),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .size(48.dp)
                    .background(if (current) MaterialTheme.colorScheme.primary else Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (playingHere) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                    contentDescription = null,
                    tint = Palette.black,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

// A line in place of the songs ("Charts aren't available right now…").
@Composable
internal fun SongsMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.s2),
    )
}

// "Genres": a rail of genre tiles, each opening its chart.
@Composable
internal fun GenreRail(genres: List<Genre>, onOpen: (Genre) -> Unit, modifier: Modifier = Modifier) {
    Shelf(modifier = modifier, spacing = 10.dp) {
        items(genres, key = { it.id }) { genre ->
            GenreTile(name = genre.name, genreId = genre.id, imageUrl = genre.image, onClick = { onOpen(genre) })
        }
    }
}

// Grey shapes in the places of the artists, cards and rows while Home loads.
@Composable
internal fun HomeSkeleton(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.components_loading)
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label }) {
        HeaderSkeleton(width = 150.dp)
        Row(
            modifier = Modifier
                // Wider than the screen, cut off at the edge like the rail.
                .horizontalScroll(rememberScrollState(), enabled = false)
                .padding(horizontal = Spacing.screenEdge),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            repeat(5) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                    Skeleton(Modifier.size(ArtistSize), CircleShape)
                    Skeleton(Modifier.width(48.dp).height(10.dp))
                }
            }
        }
        Spacer(Modifier.height(SectionGap))
        HeaderSkeleton(width = 120.dp)
        SongsSkeleton()
    }
}

// The songs section while an artist's top songs load: a card and three rows.
@Composable
internal fun SongsSkeleton(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.home_loading_songs)
    Column(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Skeleton(
                Modifier.padding(start = Spacing.screenEdge).width(cardWidth(maxWidth)).height(CardHeight),
                RoundedCornerShape(Radius.hero),
            )
        }
        Column {
            repeat(3) { i -> TrackRowSkeleton(showNumber = true, titleWidth = (160 - i * 24).dp) }
        }
    }
}

// A section title's place: a bar the size of the text, in a 48dp-tall header like SectionHeader.
@Composable
private fun HeaderSkeleton(width: Dp) {
    Box(Modifier.height(48.dp).padding(horizontal = Spacing.screenEdge), contentAlignment = Alignment.CenterStart) {
        Skeleton(Modifier.width(width).height(22.dp))
    }
}

// Between Home's sections. The section headers are 48dp tall (Android's touch size), which already
// leaves some space above their text, so this plus that comes to about the design's 32.
internal val SectionGap = Spacing.s6
