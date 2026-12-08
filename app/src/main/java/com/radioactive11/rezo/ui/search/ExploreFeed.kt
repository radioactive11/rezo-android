package com.radioactive11.rezo.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Genre
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.data.model.Trending
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.data.model.TrendingPlaylist
import com.radioactive11.rezo.data.model.toTrack
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.GenreTile
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

// What the Explore feed's taps do. The defaults do nothing, for previews and screenshots.
@Immutable
class ExploreActions(
    // A songs chart's song ([index]), or its play button (null): plays [songs] as the queue.
    val onPlaySongs: (songs: List<Track>, index: Int?, name: String) -> Unit = { _, _, _ -> },
    // The albums chart's play button: plays its #1.
    val onPlayAlbums: (top: TrendingAlbum) -> Unit = {},
    val onOpenAlbum: (TrendingAlbum) -> Unit = {},
    val onPlaylist: (TrendingPlaylist) -> Unit = {},
    val onGenre: (Genre) -> Unit = {},
    val onAllGenres: () -> Unit = {},
    val onRetry: () -> Unit = {},
    // A chart song's or album's long-press menu (handoff 11). Null: no menus (previews).
    val onMenu: ((MenuSubject) -> Unit)? = null,
)

/**
 * Explore, as the Search tab shows it under the search bar (iOS Explore + Search handoff 22c
 * "Editorial", as the iPhone app's ExploreFeed builds it): Apple's top playlists as big paging
 * cards, the charts as cards of their top three, and the genre tiles.
 *
 * Not here until the server has the data: new releases (the top playlists take their place),
 * regional charts and moods. Top playlists say so when tapped until their page is built.
 */
internal fun LazyListScope.exploreFeed(state: ExploreState, playing: NowPlaying, actions: ExploreActions) {
    item(key = "explore-title", contentType = "title") {
        Text(
            text = stringResource(R.string.search_explore),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.s4, bottom = Spacing.s6)
                .semantics { heading() },
        )
    }

    val genresFailed = state.genres is Loadable.Failed
    when (val trending = state.trending) {
        Loadable.Loading -> item(key = "explore-skeleton", contentType = "skeleton") { FeedSkeleton() }
        // Nothing at all could load: one message with a way to try again.
        Loadable.Failed -> if (genresFailed) {
            item(key = "explore-error", contentType = "error") {
                ErrorState(
                    title = stringResource(R.string.search_explore_failed_title),
                    onRetry = actions.onRetry,
                )
            }
        } else {
            item(key = "explore-failed", contentType = "message") {
                Text(
                    text = stringResource(R.string.search_explore_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.screenEdge).padding(bottom = Spacing.sectionGap),
                )
            }
        }
        is Loadable.Loaded -> charts(trending.value, playing, actions)
    }

    val tiles = state.genres.valueOrNull?.let(GenreDirectory::withCharts).orEmpty()
    if (tiles.isNotEmpty()) {
        item(key = "genres-header", contentType = "header") {
            SectionHeader(
                title = stringResource(R.string.search_genres),
                actionLabel = stringResource(R.string.search_all_genres),
                onClick = actions.onAllGenres,
            )
        }
        item(key = "genres", contentType = "genres") {
            Shelf(modifier = Modifier.padding(top = Spacing.s2), spacing = 10.dp) {
                items(tiles, key = { it.id }) { genre ->
                    GenreTile(name = genre.name, genreId = genre.id, imageUrl = genre.image, onClick = { actions.onGenre(genre) })
                }
            }
        }
    }
}

// The top playlists' cards, then the songs and albums charts.
private fun LazyListScope.charts(trending: Trending, playing: NowPlaying, actions: ExploreActions) {
    val playlists = trending.playlists.orEmpty().take(8)
    val songs = trending.songs.orEmpty()
    val albums = trending.albums.orEmpty()

    if (playlists.isNotEmpty()) {
        item(key = "playlists", contentType = "playlists") {
            PlaylistCards(playlists, onClick = actions.onPlaylist, modifier = Modifier.padding(bottom = Spacing.sectionGap))
        }
    }
    if (songs.isNotEmpty() || albums.isNotEmpty()) {
        item(key = "charts-header", contentType = "header") {
            SectionHeader(stringResource(R.string.search_charts))
        }
        item(key = "charts", contentType = "charts") {
            val songsName = trending.songsChartName?.ifEmpty { null } ?: stringResource(R.string.search_top_songs)
            val albumsName = trending.albumsChartName?.ifEmpty { null } ?: stringResource(R.string.search_top_albums)
            val tracks = remember(songs) { songs.map { it.toTrack() } }
            BoxWithConstraints(Modifier.padding(top = Spacing.s2, bottom = Spacing.sectionGap)) {
                // Wide enough that the next card peeks in from the side.
                val width = maxWidth - 80.dp
                Shelf {
                    if (tracks.isNotEmpty()) {
                        item(key = "songs") { SongsChart(songsName, tracks, playing, actions, Modifier.width(width)) }
                    }
                    if (albums.isNotEmpty()) {
                        item(key = "albums") { AlbumsChart(albumsName, albums, playing, actions, Modifier.width(width)) }
                    }
                }
            }
        }
    }
}

// Big paging cards: Apple's top playlists (the design's new releases, which the server doesn't
// have yet).
@Composable
private fun PlaylistCards(playlists: List<TrendingPlaylist>, onClick: (TrendingPlaylist) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val width = maxWidth - 64.dp
        Shelf {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistCard(playlist, onClick = { onClick(playlist) }, modifier = Modifier.width(width))
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: TrendingPlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(26.dp)
    val kicker = stringResource(R.string.search_top_playlist)
    Box(
        modifier
            .height(230.dp)
            .clip(shape)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = true) {},
    ) {
        Artwork(playlist.image, contentDescription = null, shape = ArtworkShape.Square, placeholderColor = Palette.surfaceCard, modifier = Modifier.matchParentSize())
        // Dark at the bottom, so the white text reads on any cover.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = Spacing.s6, end = Spacing.s6, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.s1),
        ) {
            Text(
                text = kicker.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.05.em),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 29.sp, letterSpacing = (-0.03).em),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            playlist.curatorName?.ifEmpty { null }?.let { curator ->
                Text(
                    text = curator,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// The songs chart's top three. Play starts it from #1 with the whole chart queued; a row plays from
// that song.
@Composable
private fun SongsChart(name: String, songs: List<Track>, playing: NowPlaying, actions: ExploreActions, modifier: Modifier) {
    val fromHere = songs.any { it.id == playing.trackId }
    ChartCard(name, playing = fromHere && playing.isPlaying, onPlay = { actions.onPlaySongs(songs, null, name) }, modifier = modifier) {
        songs.take(3).forEachIndexed { index, track ->
            ChartRow(
                rank = index + 1,
                current = track.id == playing.trackId,
                imageUrl = track.image,
                title = track.title,
                subtitle = track.artist,
                onClick = { actions.onPlaySongs(songs, index, name) },
                onLongClick = actions.onMenu?.let { menu -> { menu(MenuSubject.Song(track)) } },
            )
        }
    }
}

// The albums chart's top three, each opening its album. Play starts #1 from its first song.
@Composable
private fun AlbumsChart(name: String, albums: List<TrendingAlbum>, playing: NowPlaying, actions: ExploreActions, modifier: Modifier) {
    val top = albums.first()
    val fromTop = playing.albumId == top.amId
    ChartCard(name, playing = fromTop && playing.isPlaying, onPlay = { actions.onPlayAlbums(top) }, modifier = modifier) {
        albums.take(3).forEachIndexed { index, album ->
            ChartRow(
                rank = index + 1,
                current = album.amId == playing.albumId,
                imageUrl = album.image,
                title = album.name,
                subtitle = album.artistName,
                onClick = { actions.onOpenAlbum(album) },
                onLongClick = actions.onMenu?.let { menu -> { menu(MenuSubject.Album(MenuAlbum.of(album))) } },
            )
        }
    }
}

// A chart as a card: its name and a white play button, then its top three.
@Composable
private fun ChartCard(
    title: String,
    playing: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    rows: @Composable () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Palette.surfaceCard)
            .padding(top = Spacing.s4, bottom = Spacing.s3),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.s6, end = Spacing.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            val label = stringResource(if (playing) R.string.search_pause_named else R.string.search_play_named, title)
            // A 32dp circle; Material keeps the touch area 48dp.
            FilledIconButton(
                onClick = onPlay,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Palette.black),
                modifier = Modifier.size(32.dp).semantics { contentDescription = label },
            ) {
                Icon(
                    painterResource(if (playing) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        rows()
    }
}

// One of a chart card's rows: rank, cover, title (orange while it's on) and artist.
@Composable
private fun ChartRow(
    rank: Int,
    current: Boolean,
    imageUrl: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val nowPlaying = stringResource(R.string.components_now_playing)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = true) { if (current) stateDescription = nowPlaying }
            .padding(horizontal = Spacing.s6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = if (current) MaterialTheme.colorScheme.primary else Palette.gray500,
            modifier = Modifier.width(18.dp),
        )
        Artwork(imageUrl, contentDescription = null, shape = ArtworkShape.Rounded, modifier = Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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

// Explore while its charts load: a big card, a section title and a chart card, each peeking from
// the side like the real ones.
@Composable
private fun FeedSkeleton() {
    val label = stringResource(R.string.search_loading_explore)
    Column(
        Modifier.padding(bottom = Spacing.sectionGap).semantics(mergeDescendants = true) { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(Spacing.sectionGap),
    ) {
        Skeleton(
            Modifier.padding(start = Spacing.screenEdge, end = 44.dp).fillMaxWidth().height(230.dp),
            RoundedCornerShape(26.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sectionTitleGap)) {
            Skeleton(Modifier.padding(start = Spacing.screenEdge).width(96.dp).height(22.dp))
            Skeleton(
                Modifier.padding(start = Spacing.screenEdge, end = 60.dp).fillMaxWidth().height(226.dp),
                RoundedCornerShape(22.dp),
            )
        }
    }
}
