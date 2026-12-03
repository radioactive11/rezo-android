package com.radioactive11.rezo.ui.artist

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.ArtistTile
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.CoverTile
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.TrackListSkeleton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import java.util.Locale

// The artist page's sections, below the hero, in the handoff's order. Each adds its own items to
// the page's list, and leaves itself out when there's nothing to show.

// How many Popular songs show before "Show all".
private const val POPULAR_SHOWN = 5

// Popular: the top songs as rows (rank, cover, title over album: Apple gives no play counts).
// Tapping one plays it with the rest after it.
internal fun LazyListScope.popularSection(
    songs: Loadable<List<Track>>,
    showAll: Boolean,
    onShowAll: () -> Unit,
    playing: PlayingNow,
    actions: ArtistActions,
) {
    // Nearer the hero than sections are to each other: the hero's foot already leaves a gap.
    item(key = "popular-title", contentType = "title") {
        SectionHeader(stringResource(R.string.artist_popular), Modifier.padding(top = Spacing.s6))
    }
    when (songs) {
        Loadable.Loading -> item(key = "popular-loading") { TrackListSkeleton(rows = POPULAR_SHOWN, showNumber = true) }
        Loadable.Failed -> item(key = "popular-failed") { SectionNote(stringResource(R.string.artist_top_songs_failed)) }
        is Loadable.Loaded -> {
            val all = songs.value
            if (all.isEmpty()) {
                item(key = "popular-empty") { SectionNote(stringResource(R.string.artist_no_top_songs)) }
            }
            val shown = if (showAll) all else all.take(POPULAR_SHOWN)
            itemsIndexed(shown, key = { _, song -> "popular-${song.id}" }, contentType = { _, _ -> "song" }) { index, song ->
                val haptics = rememberHaptics()
                val menu = actions.onSongMenu
                TrackRow(
                    title = song.title,
                    subtitle = song.album,
                    artworkUrl = song.image,
                    number = index + 1,
                    isCurrent = song.id == playing.trackId,
                    isPlaying = playing.isPlaying,
                    onClick = {
                        haptics.tap()
                        actions.onPlaySong(index)
                    },
                    onLongClick = menu?.let { { it(song) } },
                    trailing = menu?.let { { MoreButton(onClick = { it(song) }) } },
                )
            }
            if (all.size > POPULAR_SHOWN) {
                item(key = "popular-more", contentType = "more") {
                    TextButton(onClick = onShowAll, modifier = Modifier.padding(start = Spacing.s4)) {
                        Text(
                            text = if (showAll) {
                                stringResource(R.string.artist_show_less)
                            } else {
                                stringResource(R.string.artist_show_all, all.size)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

// The newest release as a card: cover, "Out now" (for 30 days) or its year, title, type and song
// count, and a play button. Tapping the card opens it.
internal fun LazyListScope.latestRelease(
    release: Release,
    playing: PlayingNow,
    loading: Boolean,
    actions: ArtistActions,
) {
    item(key = "latest-title", contentType = "title") {
        SectionHeader(stringResource(R.string.artist_latest_release), Modifier.padding(top = Spacing.sectionGap))
    }
    item(key = "latest", contentType = "latest") {
        LatestReleaseCard(
            release = release,
            playingThis = playing.albumId == release.id && playing.isPlaying,
            loading = loading,
            onOpen = { actions.onOpenRelease(release) },
            onPlay = { actions.onPlayRelease(release) },
            onLongClick = actions.onReleaseMenu?.let { { it(release) } },
        )
    }
}

@Composable
private fun LatestReleaseCard(
    release: Release,
    playingThis: Boolean,
    loading: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(Radius.card)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .padding(horizontal = Spacing.cardEdge)
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.artist_open_release),
                onClick = onOpen,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.s5),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Artwork(
                url = release.image,
                contentDescription = null,
                shape = RoundedCornerShape(Radius.lg),
                fallbackIcon = R.drawable.ic_album,
                modifier = Modifier.size(88.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val tag = if (release.isRecent) stringResource(R.string.artist_out_now) else release.year?.toString()
                if (tag != null) {
                    Text(
                        text = tag.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.05.em),
                        fontWeight = FontWeight.SemiBold,
                        color = if (release.isRecent) MaterialTheme.colorScheme.primary else Palette.textTertiary,
                    )
                }
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = release.details(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledIconButton(
                onClick = {
                    haptics.tap()
                    onPlay()
                },
                // Material's standard 40dp circle, with the usual 48dp to tap.
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Palette.white,
                    contentColor = Palette.black,
                ),
            ) {
                if (loading) {
                    CircularProgressIndicator(color = Palette.black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        painter = painterResource(if (playingThis) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                        contentDescription = stringResource(
                            if (playingThis) R.string.artist_pause_release else R.string.artist_play_release,
                            release.title,
                        ),
                    )
                }
            }
        }
    }
}

// Discography: every release as covers in a shelf, newest first. The title opens them all as a grid.
internal fun LazyListScope.discographySection(releases: Loadable<List<Release>>, actions: ArtistActions) {
    if (releases is Loadable.Failed || releases.valueOrNull?.isEmpty() == true) return
    item(key = "discography-title", contentType = "title") {
        SectionHeader(
            title = stringResource(R.string.artist_discography),
            onClick = actions.onOpenDiscography,
            modifier = Modifier.padding(top = Spacing.sectionGap),
        )
    }
    item(key = "discography", contentType = "shelf") {
        Shelf {
            val loaded = releases.valueOrNull
            if (loaded == null) {
                items(3) { CoverTileSkeleton() }
            } else {
                items(loaded, key = { it.id }) { release ->
                    CoverTile(
                        title = release.title,
                        subtitle = release.kindAndYear(),
                        artworkUrl = release.image,
                        onClick = { actions.onOpenRelease(release) },
                        onLongClick = actions.onReleaseMenu?.let { { it(release) } },
                    )
                }
            }
        }
    }
}

// A shelf cover while it loads.
@Composable
internal fun CoverTileSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.width(Sizes.shelfCover), verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        Skeleton(Modifier.size(Sizes.shelfCover), RoundedCornerShape(Radius.tile))
        Skeleton(Modifier.width(96.dp).height(12.dp))
    }
}

// About: a card with a wide photo (fading into the card) carrying where they're from and when they
// were born or formed, then the bio cut to three lines; tapping the bio shows all of it.
internal fun LazyListScope.aboutSection(
    artist: Artist,
    photoUrl: String?,
    expanded: Boolean,
    onExpand: () -> Unit,
) {
    val bio = artist.bio?.trim().orEmpty()
    val facts = facts(artist)
    if (bio.isEmpty() && facts.isEmpty()) return
    item(key = "about-title", contentType = "title") {
        SectionHeader(stringResource(R.string.artist_about), Modifier.padding(top = Spacing.sectionGap))
    }
    item(key = "about", contentType = "about") {
        AboutCard(photoUrl, facts, bio, expanded, onExpand)
    }
}

// A fact on the About card: "Lisbon" / From, "13 December 1994" / Born.
private data class Fact(val value: String, val label: Int)

// Where they're from (the first part: "West Reading" of "West Reading, PA, United States") and when
// they were born or formed.
private fun facts(artist: Artist): List<Fact> = listOfNotNull(
    artist.origin?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }?.let { Fact(it, R.string.artist_from) },
    artist.bornOrFormed?.takeIf { it.isNotBlank() }?.let {
        Fact(it, if (artist.isGroup == true) R.string.artist_formed else R.string.artist_born)
    },
)

@Composable
private fun AboutCard(photoUrl: String?, facts: List<Fact>, bio: String, expanded: Boolean, onExpand: () -> Unit) {
    val card = MaterialTheme.colorScheme.surfaceContainer
    Surface(
        shape = RoundedCornerShape(Radius.card),
        color = card,
        modifier = Modifier.padding(horizontal = Spacing.cardEdge).fillMaxWidth(),
    ) {
        Column {
            if (photoUrl != null) {
                Box(Modifier.fillMaxWidth().height(180.dp)) {
                    Artwork(photoUrl, contentDescription = null, shape = ArtworkShape.Square, modifier = Modifier.matchParentSize())
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Brush.verticalGradient(0.4f to card.copy(alpha = 0f), 1f to card)),
                    )
                    FactList(facts, Modifier.align(Alignment.BottomStart).padding(start = Spacing.s6, end = Spacing.s6, bottom = Spacing.s5))
                }
            } else {
                FactList(facts, Modifier.padding(start = Spacing.s6, end = Spacing.s6, top = Spacing.s6))
            }
            if (bio.isEmpty()) {
                Spacer(Modifier.height(Spacing.s6))
            } else {
                Bio(bio, expanded, onExpand)
            }
        }
    }
}

@Composable
private fun FactList(facts: List<Fact>, modifier: Modifier = Modifier) {
    if (facts.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s7)) {
        facts.forEach { fact ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = fact.value,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.white,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(fact.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.white.copy(alpha = 0.7f),
                )
            }
        }
    }
}

// The bio, three lines until it's tapped. "Read more" only shows when there's more to read.
@Composable
private fun Bio(bio: String, expanded: Boolean, onExpand: () -> Unit) {
    var cut by remember(bio) { mutableStateOf(false) }
    val canExpand = cut || expanded
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canExpand) Modifier.clickable(role = Role.Button, onClick = onExpand) else Modifier)
            .animateContentSize()
            .padding(start = Spacing.s6, end = Spacing.s6, top = Spacing.s5, bottom = Spacing.s6),
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        Text(
            text = bio,
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.gray200,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) cut = it.hasVisualOverflow },
        )
        if (canExpand) {
            Text(
                text = stringResource(if (expanded) R.string.artist_show_less else R.string.artist_read_more),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Fans also like: similar artists as round portraits in a shelf, each opening their page.
internal fun LazyListScope.fansAlsoLikeSection(similar: Loadable<List<Artist>>, actions: ArtistActions) {
    if (similar is Loadable.Failed || similar.valueOrNull?.isEmpty() == true) return
    item(key = "fans-title", contentType = "title") {
        SectionHeader(stringResource(R.string.artist_fans_also_like), Modifier.padding(top = Spacing.sectionGap))
    }
    item(key = "fans", contentType = "shelf") {
        Shelf(spacing = Spacing.s6) {
            val loaded = similar.valueOrNull
            if (loaded == null) {
                items(4) { ArtistTileSkeleton() }
            } else {
                items(loaded, key = { it.amId }) { artist ->
                    ArtistTile(
                        name = artist.title,
                        imageUrl = artist.image,
                        onClick = { actions.onOpenArtist(artist) },
                        onLongClick = actions.onArtistMenu?.let { { it(artist) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistTileSkeleton() {
    Column(
        Modifier.width(Sizes.artistPortrait),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Skeleton(Modifier.size(Sizes.artistPortrait).padding(5.dp), CircleShape)
        Skeleton(Modifier.width(64.dp).height(11.dp))
    }
}

// A line in place of a section's content ("No top songs yet.").
@Composable
internal fun SectionNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = Spacing.screenEdge),
    )
}
