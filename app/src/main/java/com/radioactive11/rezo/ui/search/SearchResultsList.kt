package com.radioactive11.rezo.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.AlbumResult
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.search.RecentSearches
import com.radioactive11.rezo.ui.components.ArtistTile
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.CoverTile
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.TrackRowSkeleton
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing

// What the search layer's taps do. The defaults do nothing, for previews and screenshots.
@Immutable
class SearchActions(
    val onRecent: (RecentSearches.Item) -> Unit = {},
    val onRemoveRecent: (RecentSearches.Item) -> Unit = {},
    val onClearRecents: () -> Unit = {},
    // A song found: plays it on its own.
    val onSong: (Track) -> Unit = {},
    val onArtist: (Artist) -> Unit = {},
    val onAlbum: (AlbumResult) -> Unit = {},
    // The top result's orange button.
    val onPlayTop: (TopResult) -> Unit = {},
    val onRetry: () -> Unit = {},
    // A result's long-press menu (handoff 11). Null: no menus (previews).
    val onMenu: ((MenuSubject) -> Unit)? = null,
)

// A recent result's menu: the song, artist or album (a typed search has none).
private fun RecentSearches.Item.menuSubject(): MenuSubject? = when (this) {
    is RecentSearches.Item.Query -> null
    is RecentSearches.Item.Artist -> MenuSubject.Artist(Artist(amId = opened.id, title = opened.title, image = opened.image))
    is RecentSearches.Item.Album -> MenuSubject.Album(MenuAlbum(opened.id, opened.title, artist = null, image = opened.image.orEmpty()))
    is RecentSearches.Item.Song -> MenuSubject.Song(track)
}

private val TopResult.menuSubject: MenuSubject
    get() = when (this) {
        is TopResult.ArtistMatch -> MenuSubject.Artist(artist)
        is TopResult.AlbumMatch -> MenuSubject.Album(MenuAlbum.of(album))
        is TopResult.SongMatch -> MenuSubject.Song(track)
    }

// [subject]'s menu as a long press, when there are menus.
private fun SearchActions.menuFor(subject: MenuSubject?): (() -> Unit)? {
    val open = onMenu ?: return null
    return subject?.let { { open(it) } }
}

/**
 * Recent searches and opened results, up to six, each removable (the iPhone app's RecentList).
 * Tapping a search runs it again; tapping a result opens it (or plays the song).
 */
internal fun LazyListScope.recentList(recents: List<RecentSearches.Item>, actions: SearchActions) {
    if (recents.isEmpty()) {
        item(key = "recent-hint", contentType = "hint") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.s9, vertical = Spacing.s11),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.s5),
            ) {
                Icon(painterResource(R.drawable.ic_search), null, tint = Palette.gray500, modifier = Modifier.size(36.dp))
                Text(
                    text = stringResource(R.string.search_recent_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }
    item(key = "recent-header", contentType = "header") {
        SectionHeader(
            title = stringResource(R.string.search_recent),
            actionLabel = stringResource(R.string.search_recent_clear),
            onClick = actions.onClearRecents,
        )
    }
    items(recents.take(RECENTS_SHOWN), key = { "recent-${it.id}" }, contentType = { "recent" }) { item ->
        RecentRow(
            item,
            onClick = { actions.onRecent(item) },
            onRemove = { actions.onRemoveRecent(item) },
            onLongClick = actions.menuFor(item.menuSubject()),
            modifier = Modifier.animateItem(),
        )
    }
}

private const val RECENTS_SHOWN = 6

// One recent search or result: a clock for a search, the portrait or cover for a result, then its
// title, what it is, and an × to take it off the list.
@Composable
private fun RecentRow(
    item: RecentSearches.Item,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val (title, subtitle) = when (item) {
        is RecentSearches.Item.Query -> item.text to stringResource(R.string.search_recent_query)
        is RecentSearches.Item.Artist -> item.opened.title to item.opened.subtitle
        is RecentSearches.Item.Album -> item.opened.title to item.opened.subtitle
        is RecentSearches.Item.Song -> item.opened.title to item.opened.subtitle
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(start = Spacing.screenEdge, end = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
        ) {
            when (item) {
                is RecentSearches.Item.Query -> Box(
                    Modifier.size(48.dp).background(Palette.gray850, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_history), null, tint = Palette.gray400, modifier = Modifier.size(22.dp))
                }
                is RecentSearches.Item.Artist -> RecentArt(item.opened.image, ArtworkShape.Circle, R.drawable.ic_person)
                is RecentSearches.Item.Album -> RecentArt(item.opened.image, RoundedCornerShape(10.dp), R.drawable.ic_album)
                is RecentSearches.Item.Song -> RecentArt(item.opened.image, RoundedCornerShape(10.dp), R.drawable.ic_music_note)
            }
            RowText(title, subtitle)
        }
        IconButton(onClick = onRemove) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.search_recent_remove, title),
                tint = Palette.gray400,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RecentArt(url: String?, shape: Shape, @DrawableRes fallback: Int) {
    Artwork(url, contentDescription = null, shape = shape, fallbackIcon = fallback, modifier = Modifier.size(48.dp))
}

@Composable
private fun RowText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The results while you type (the iPhone app's SearchResultsView): a placeholder until the first
 * ones arrive; then the top result, up to four songs, and rails of artists and albums. Results for
 * an earlier query ([stale]) stay up, dimmed, until the next ones arrive.
 */
internal fun LazyListScope.searchResults(
    results: SearchResults?,
    stale: Boolean,
    playing: NowPlaying,
    actions: SearchActions,
) {
    when {
        results == null -> item(key = "results-skeleton", contentType = "skeleton") { ResultsSkeleton() }
        results.failed -> item(key = "results-failed", contentType = "message") {
            ErrorState(
                title = stringResource(R.string.search_failed_title),
                message = stringResource(R.string.search_failed_message),
                onRetry = actions.onRetry,
            )
        }
        results.isEmpty -> item(key = "results-empty", contentType = "message") {
            EmptyState(
                title = stringResource(R.string.search_no_results_title, results.query),
                message = stringResource(R.string.search_no_results_message),
                icon = R.drawable.ic_search,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        else -> found(results, stale, playing, actions)
    }
}

private fun LazyListScope.found(results: SearchResults, stale: Boolean, playing: NowPlaying, actions: SearchActions) {
    // Says how many results there are to TalkBack when they change ("12 results").
    item(key = "results-count", contentType = "count") {
        val count = pluralStringResource(R.plurals.search_result_count, results.count, results.count)
        Box(Modifier.fillMaxWidth().height(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = count })
    }
    results.top?.let { top ->
        item(key = "top-header", contentType = "header") {
            Dimmed(stale) { SectionHeader(stringResource(R.string.search_top_result)) }
        }
        item(key = "top", contentType = "top") {
            Dimmed(stale) {
                TopResultCard(
                    top,
                    playing,
                    actions,
                    Modifier.padding(top = Spacing.s2, bottom = Spacing.s7),
                    onLongClick = actions.menuFor(top.menuSubject),
                )
            }
        }
    }
    if (results.songs.isNotEmpty()) {
        item(key = "songs-header", contentType = "header") {
            Dimmed(stale) { SectionHeader(stringResource(R.string.search_songs)) }
        }
        items(results.songs.take(SearchResults.SONGS_SHOWN), key = { "song-${it.id}" }, contentType = { "song" }) { track ->
            Dimmed(stale) {
                TrackRow(
                    title = track.title,
                    subtitle = stringResource(R.string.search_song_subtitle, track.artist),
                    onClick = { actions.onSong(track) },
                    artworkUrl = track.image,
                    isCurrent = track.id == playing.trackId,
                    isPlaying = playing.isPlaying,
                    onLongClick = actions.menuFor(MenuSubject.Song(track)),
                )
            }
        }
        item(key = "songs-gap", contentType = "gap") { Box(Modifier.height(Spacing.s7)) }
    }
    if (results.artists.isNotEmpty()) {
        item(key = "artists-header", contentType = "header") {
            Dimmed(stale) { SectionHeader(stringResource(R.string.search_artists)) }
        }
        item(key = "artists", contentType = "artists") {
            Dimmed(stale) {
                Shelf(modifier = Modifier.padding(top = Spacing.s2, bottom = Spacing.s7), spacing = Spacing.s6) {
                    items(results.artists.take(SearchResults.RAIL_SHOWN), key = { it.amId }) { artist ->
                        ArtistTile(
                            name = artist.title,
                            imageUrl = artist.image,
                            onClick = { actions.onArtist(artist) },
                            size = 88.dp,
                            onLongClick = actions.menuFor(MenuSubject.Artist(artist)),
                        )
                    }
                }
            }
        }
    }
    if (results.albums.isNotEmpty()) {
        item(key = "albums-header", contentType = "header") {
            Dimmed(stale) { SectionHeader(stringResource(R.string.search_albums)) }
        }
        item(key = "albums", contentType = "albums") {
            Dimmed(stale) {
                Shelf(modifier = Modifier.padding(top = Spacing.s2)) {
                    items(results.albums.take(SearchResults.RAIL_SHOWN), key = { it.amId }) { album ->
                        CoverTile(
                            title = album.title,
                            subtitle = albumSubtitle(album),
                            artworkUrl = album.image,
                            onClick = { actions.onAlbum(album) },
                            width = 132.dp,
                            isCurrent = album.amId == playing.albumId,
                            isPlaying = playing.isPlaying,
                            onLongClick = actions.menuFor(MenuSubject.Album(MenuAlbum.of(album))),
                        )
                    }
                }
            }
        }
    }
}

// Results for an earlier query, at 60% while the next ones load.
@Composable
private fun Dimmed(stale: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (stale) 0.6f else 1f, Motion.rezo(160), label = "stale")
    Box(Modifier.alpha(alpha)) { content() }
}

// "Album · Okomi", or "Album" when the artist isn't known.
@Composable
private fun albumSubtitle(album: AlbumResult): String =
    album.artistName?.let { stringResource(R.string.search_album_subtitle, it) } ?: stringResource(R.string.search_album)

/**
 * The best match in a card: tapping it opens the artist or album (or plays the song); its orange
 * button plays the artist's top songs, the album, or the song.
 */
@Composable
private fun TopResultCard(
    top: TopResult,
    playing: NowPlaying,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val shown = when (top) {
        is TopResult.ArtistMatch -> TopShown(top.artist.title, stringResource(R.string.search_artist), top.artist.image, round = true)
        is TopResult.AlbumMatch -> TopShown(top.album.title, albumSubtitle(top.album), top.album.image)
        is TopResult.SongMatch -> TopShown(
            title = top.track.title,
            subtitle = stringResource(R.string.search_song_subtitle, top.track.artist),
            image = top.track.image,
            current = top.track.id == playing.trackId,
        )
    }
    val pause = shown.current && playing.isPlaying
    val open = {
        when (top) {
            is TopResult.ArtistMatch -> actions.onArtist(top.artist)
            is TopResult.AlbumMatch -> actions.onAlbum(top.album)
            is TopResult.SongMatch -> actions.onSong(top.track)
        }
    }
    val nowPlaying = stringResource(R.string.components_now_playing)
    Row(
        modifier
            .padding(horizontal = Spacing.cardEdge)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Palette.surfaceCard)
            .combinedClickable(role = Role.Button, onClick = open, onLongClick = onLongClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) { if (shown.current) stateDescription = nowPlaying },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Artwork(
                url = shown.image,
                contentDescription = null,
                shape = if (shown.round) ArtworkShape.Circle else RoundedCornerShape(Radius.tile),
                fallbackIcon = if (shown.round) R.drawable.ic_person else R.drawable.ic_album,
                modifier = Modifier.size(84.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = shown.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (shown.current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shown.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val label = stringResource(if (pause) R.string.search_pause_named else R.string.search_play_named, shown.title)
        FilledIconButton(
            onClick = { actions.onPlayTop(top) },
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        ) {
            Icon(painterResource(if (pause) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled), null)
        }
    }
}

// What the top result's card shows. [round] for an artist's portrait; [current] when it's the
// song that's on.
private data class TopShown(
    val title: String,
    val subtitle: String,
    val image: String?,
    val round: Boolean = false,
    val current: Boolean = false,
)

// Results while the first ones load: a title, the top result's card, a title and four rows.
@Composable
private fun ResultsSkeleton() {
    val label = stringResource(R.string.search_searching)
    Column(
        Modifier.padding(top = Spacing.s5).semantics(mergeDescendants = true) { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Skeleton(Modifier.padding(start = Spacing.screenEdge).width(112.dp).height(22.dp))
        Skeleton(Modifier.padding(horizontal = Spacing.cardEdge).fillMaxWidth().height(112.dp), RoundedCornerShape(22.dp))
        Skeleton(Modifier.padding(start = Spacing.screenEdge, top = Spacing.s4).width(80.dp).height(22.dp))
        Column {
            repeat(4) { i -> TrackRowSkeleton(titleWidth = (180 - (i % 3) * 30).dp) }
        }
    }
}
