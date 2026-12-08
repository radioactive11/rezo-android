package com.radioactive11.rezo.ui.album

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.ShareLinks
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.artist.HeroBackdrop
import com.radioactive11.rezo.ui.artist.HeroPage
import com.radioactive11.rezo.ui.artist.HeroShade
import com.radioactive11.rezo.ui.artist.PlayingNow
import com.radioactive11.rezo.ui.artist.SEPARATOR
import com.radioactive11.rezo.ui.artist.label
import com.radioactive11.rezo.ui.artist.shareLink
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.PlayShuffleButtons
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.TrackListSkeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

// An album, EP or single (handoff 04_album_21b "Full bleed", as the iPhone app's AlbumView builds
// it), from Route.Album. [title] shows before the page loads, when the link that opened it knew it.
@Composable
fun AlbumScreen(id: String, title: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val viewModel = viewModel { AlbumViewModel(id, title, app) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by AppGraph.player.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current

    val actions = remember(viewModel, navigator, context, menus) {
        AlbumActions(
            onBack = { navigator.back() },
            onRetry = viewModel::load,
            onShare = {
                val current = viewModel.state.value
                context.shareLink(ShareLinks.album(current.id), listOfNotNull(current.title, current.artistName).joinToString(SEPARATOR))
            },
            onPlay = viewModel::play,
            onShuffle = viewModel::shuffle,
            onPlayTrack = viewModel::playTrack,
            onOpenArtist = {
                val current = viewModel.state.value
                current.artistId?.let { navigator.open(Route.Artist(it, current.artistName)) }
            },
            onOpenRelease = { release -> navigator.open(Route.Album(release.id, release.title)) },
            onOpenDiscography = {
                val current = viewModel.state.value
                current.artistId?.let { navigator.open(Route.Discography(it, current.artist?.title ?: current.artistName)) }
            },
            onPageMenu = {
                val current = viewModel.state.value
                current.album.valueOrNull?.let { album ->
                    menus.open(MenuSubject.Album(MenuAlbum(current.id, current.title, current.artistName, current.artistId, album.image)))
                }
            },
            // Go to album would go nowhere: this is it.
            onTrackMenu = { track -> menus.open(MenuSubject.Song(track), showsAlbum = false) },
            onReleaseMenu = { release ->
                val current = viewModel.state.value
                menus.open(MenuSubject.Album(MenuAlbum.of(release, current.artistName, current.artistId)))
            },
        )
    }

    AlbumContent(
        state = state,
        playing = PlayingNow(player),
        actions = actions,
        modifier = modifier,
        // Now Playing covers the page: no need to keep the cover moving under it.
        coverMoving = !navigator.isNowPlayingOpen,
    )
}

/**
 * What the page's buttons and rows do. The menu ones (handoff 11) open the long-press menus; when
 * they're null (previews), songs and covers get no ⋮ button or long press.
 */
@Immutable
data class AlbumActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlayTrack: (index: Int) -> Unit = {},
    val onOpenArtist: () -> Unit = {},
    val onOpenRelease: (Release) -> Unit = {},
    val onOpenDiscography: () -> Unit = {},
    val onPageMenu: (() -> Unit)? = null,
    val onTrackMenu: ((Track) -> Unit)? = null,
    val onReleaseMenu: ((Release) -> Unit)? = null,
)

/**
 * The album page: the cover (moving, when the album has motion art) edge to edge under the top
 * bar, with the title, artist and type · genre · year at its foot; then Play / Shuffle, the songs
 * (with a heading per disc), release info and More by the artist. The cover lags behind the
 * scroll, and the title moves into the top bar once the cover has scrolled away.
 *
 * Not here until the server has the data (as on iPhone): Add to library, editorial and liner
 * notes, popular stars, explicit badges and downloads.
 *
 * [coverMoving] false holds a moving cover still.
 */
@Composable
fun AlbumContent(
    state: AlbumState,
    playing: PlayingNow,
    actions: AlbumActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    coverMoving: Boolean = true,
) {
    if (state.album is Loadable.Failed) {
        Box(modifier.fillMaxSize()) {
            ErrorState(
                title = stringResource(R.string.album_unavailable),
                onRetry = actions.onRetry,
                modifier = Modifier.align(Alignment.Center),
            )
            DetailTopBar(title = state.title, onBack = actions.onBack)
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // A square as wide as the screen, at most 80% of its height (a phone on its side).
        val coverHeight = min(maxWidth, maxHeight * 0.8f)
        HeroPage(
            title = state.title,
            heroHeight = coverHeight,
            titleBeforeEnd = 72.dp,
            listState = listState,
            onBack = actions.onBack,
            actions = { onImage ->
                BarIconButton(
                    icon = R.drawable.ic_share,
                    contentDescription = stringResource(R.string.album_share),
                    onClick = actions.onShare,
                    onImage = onImage,
                )
                actions.onPageMenu?.let { MoreButton(onClick = it, onImage = onImage) }
            },
        ) {
            item(key = "cover", contentType = "cover") {
                AlbumCover(state, coverHeight, listState, coverMoving, actions)
            }
            when (state.album) {
                is Loadable.Loaded -> {
                    item(key = "buttons", contentType = "buttons") {
                        PlayButtons(state.tracks, playing, actions)
                    }
                    if (state.entries.isEmpty()) {
                        item(key = "no-songs") {
                            Text(
                                text = stringResource(R.string.album_songs_unavailable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.s4),
                            )
                        }
                    }
                    trackList(state, playing, actions)
                    item(key = "info", contentType = "info") { ReleaseInfo(state) }
                    moreBySection(state, actions)
                }
                else -> item(key = "loading", contentType = "loading") {
                    Column {
                        PlayShuffleButtons(onPlay = {}, onShuffle = {}, enabled = false, modifier = Modifier.padding(top = 18.dp, bottom = 14.dp))
                        TrackListSkeleton(rows = 8, showNumber = true, showArtwork = false)
                    }
                }
            }
        }
    }
}

// Play (the album from track 1, or pause / resume while it's what's on) and Shuffle.
@Composable
private fun PlayButtons(tracks: List<Track>, playing: PlayingNow, actions: AlbumActions) {
    val haptics = rememberHaptics()
    val playingHere = playing.isPlaying && tracks.any { it.id == playing.trackId }
    PlayShuffleButtons(
        onPlay = {
            haptics.thud()
            actions.onPlay()
        },
        onShuffle = {
            haptics.tap()
            actions.onShuffle()
        },
        isPlaying = playingHere,
        enabled = tracks.isNotEmpty(),
        modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
    )
}

// The cover: a square as wide as the screen, running up under the status bar. Its picture is the
// album's moving cover over the still one, lagging behind the scroll. At its foot: the title, then
// the artist and type · genre · year.
@Composable
private fun AlbumCover(state: AlbumState, height: Dp, listState: LazyListState, moving: Boolean, actions: AlbumActions) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(Palette.gray900),
    ) {
        HeroBackdrop(
            videoUrl = state.motionUrl,
            imageUrl = state.image,
            listState = listState,
            heroHeight = height,
            parallax = 0.35f,
            playing = moving,
            modifier = Modifier.matchParentSize(),
        )
        Box(Modifier.matchParentSize().background(HeroShade))
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.s5),
            verticalArrangement = Arrangement.spacedBy(Spacing.s2),
        ) {
            // 32sp, smaller for long titles so they fit on two lines.
            Text(
                text = state.title,
                style = MaterialTheme.typography.displaySmall.copy(lineHeight = 1.05.em),
                color = Palette.white,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 32.sp, stepSize = 1.sp),
                modifier = Modifier.semantics { heading() },
            )
            if (state.album is Loadable.Loading) BylineSkeleton() else CoverByline(state, actions.onOpenArtist)
        }
    }
}

// The artist line's place while the album loads, so the title doesn't jump when it arrives.
@Composable
private fun BylineSkeleton() {
    Row(
        modifier = Modifier.height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Skeleton(Modifier.size(22.dp), CircleShape)
        Skeleton(Modifier.width(120.dp).height(12.dp))
    }
}

// The artist's small photo and name in orange, opening their page (a compilation's "Various
// Artists" is plain text), then "EP · Indie soul · 2025" (albums leave their type out).
@Composable
private fun CoverByline(state: AlbumState, onOpenArtist: () -> Unit) {
    val name = state.artistName
    val meta = listOfNotNull(
        state.kind?.takeIf { it != Release.Kind.ALBUM }?.label(),
        state.genre,
        state.year,
    ).joinToString(SEPARATOR)
    if (name == null && meta.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (name != null) {
            if (state.artistId != null) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.album_open_artist), onClick = onOpenArtist)
                        .heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
                ) {
                    Artwork(
                        url = state.artist?.image,
                        contentDescription = null,
                        shape = ArtworkShape.Circle,
                        placeholderColor = Palette.white.copy(alpha = 0.15f),
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.white,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        if (meta.isNotEmpty()) {
            if (name != null) Text("·", color = Palette.white.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.white.copy(alpha = 0.62f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Preview(heightDp = 900)
@Composable
private fun AlbumContentPreview() {
    PreviewSurface {
        AlbumContent(
            state = AlbumSamples.loaded,
            playing = PlayingNow(AlbumSamples.loaded.entries[1].track.id, isPlaying = true),
            actions = AlbumActions(),
        )
    }
}
