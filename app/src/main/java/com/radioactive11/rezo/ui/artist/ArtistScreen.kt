package com.radioactive11.rezo.ui.artist

import android.app.Application
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.data.model.Release
import com.radioactive11.rezo.data.model.ShareLinks
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

// An artist's page (handoff 03_artist_20a "Hero stamp", as the iPhone app's ArtistView builds it),
// from Route.Artist. [name] shows in the header before the page loads, when the link that opened
// it knew it.
@Composable
fun ArtistScreen(id: String, name: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val viewModel = viewModel { ArtistViewModel(id, name, app) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library by AppGraph.library.state.collectAsStateWithLifecycle()
    val player by AppGraph.player.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current

    val actions = remember(viewModel, navigator, context, menus) {
        ArtistActions(
            onBack = { navigator.back() },
            onRetry = viewModel::load,
            onShare = {
                val current = viewModel.state.value
                context.shareLink(ShareLinks.artist(current.id), current.name)
            },
            onFollow = viewModel::follow,
            onPlay = viewModel::play,
            onShuffle = viewModel::shuffle,
            onPlaySong = viewModel::playSong,
            onOpenRelease = { release -> navigator.open(Route.Album(release.id, release.title)) },
            onPlayRelease = viewModel::playRelease,
            onOpenDiscography = {
                val current = viewModel.state.value
                navigator.open(Route.Discography(current.id, current.name.ifEmpty { null }))
            },
            onOpenArtist = { artist -> navigator.open(Route.Artist(artist.amId, artist.title)) },
            onPageMenu = { viewModel.state.value.artist.valueOrNull?.let { menus.open(MenuSubject.Artist(it)) } },
            // Go to artist would go nowhere: this is them.
            onSongMenu = { track -> menus.open(MenuSubject.Song(track), showsArtist = false) },
            onReleaseMenu = { release ->
                val current = viewModel.state.value
                menus.open(MenuSubject.Album(MenuAlbum.of(release, current.name, current.id)), showsArtist = false)
            },
            onArtistMenu = { artist -> menus.open(MenuSubject.Artist(artist)) },
        )
    }

    ArtistContent(
        state = state,
        following = state.followedOnServer || library.isFollowing(id),
        playing = PlayingNow(player),
        actions = actions,
        modifier = modifier,
        // Now Playing covers the page: no need to keep the background moving under it.
        heroMoving = !navigator.isNowPlayingOpen,
    )
}

/**
 * What the page's buttons and rows do. The menu ones (handoff 11) open the long-press menus; when
 * they're null (previews), rows and tiles get no ⋮ button or long press.
 */
@Immutable
data class ArtistActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onFollow: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlaySong: (index: Int) -> Unit = {},
    val onOpenRelease: (Release) -> Unit = {},
    val onPlayRelease: (Release) -> Unit = {},
    val onOpenDiscography: () -> Unit = {},
    val onOpenArtist: (Artist) -> Unit = {},
    val onPageMenu: (() -> Unit)? = null,
    val onSongMenu: ((Track) -> Unit)? = null,
    val onReleaseMenu: ((Release) -> Unit)? = null,
    val onArtistMenu: ((Artist) -> Unit)? = null,
)

/**
 * The artist page: a tall hero (the artist's moving video, else a still) with their name logo (or
 * name) and Follow / Shuffle / Play at its foot; then Popular, Latest release, Discography, About
 * and Fans also like. The hero lags behind the scroll, and the name moves into the top bar once
 * it has scrolled away. Listener and follower counts aren't shown: Apple doesn't provide them.
 *
 * [heroMoving] false holds the moving background still.
 */
@Composable
fun ArtistContent(
    state: ArtistState,
    following: Boolean,
    playing: PlayingNow,
    actions: ArtistActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    heroMoving: Boolean = true,
) {
    if (state.artist is Loadable.Failed) {
        ArtistError(state.name, actions, modifier)
        return
    }
    var showAllSongs by rememberSaveable { mutableStateOf(false) }
    var bioExpanded by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Three quarters of the page, within 480–600dp.
        val heroHeight = (maxHeight * 0.75f).coerceIn(480.dp, 600.dp)

        HeroPage(
            title = state.name,
            heroHeight = heroHeight,
            titleBeforeEnd = 80.dp,
            listState = listState,
            onBack = actions.onBack,
            actions = { onImage -> PageActions(actions, onImage) },
        ) {
            item(key = "hero", contentType = "hero") {
                ArtistHero(state, heroHeight, listState, heroMoving, following, playing, actions)
            }
            popularSection(
                songs = state.topSongs,
                showAll = showAllSongs,
                onShowAll = { showAllSongs = !showAllSongs },
                playing = playing,
                actions = actions,
            )
            state.latestRelease?.let { latestRelease(it, playing, state.loadingRelease == it.id, actions) }
            discographySection(state.releases, actions)
            state.artist.valueOrNull?.let { artist ->
                aboutSection(artist, state.aboutPhotoUrl, bioExpanded, onExpand = { bioExpanded = !bioExpanded })
            }
            fansAlsoLikeSection(state.similar, actions)
        }
    }
}

// Share, and the page's menu once there is one.
@Composable
private fun PageActions(actions: ArtistActions, onImage: Boolean) {
    BarIconButton(
        icon = R.drawable.ic_share,
        contentDescription = stringResource(R.string.artist_share),
        onClick = actions.onShare,
        onImage = onImage,
    )
    actions.onPageMenu?.let { MoreButton(onClick = it, onImage = onImage) }
}

// The artist didn't load: the page can't show without them.
@Composable
private fun ArtistError(name: String, actions: ArtistActions, modifier: Modifier) {
    Box(modifier.fillMaxSize()) {
        ErrorState(onRetry = actions.onRetry, modifier = Modifier.align(Alignment.Center))
        DetailTopBar(title = name, onBack = actions.onBack)
    }
}

// The hero: the moving background (or still) under the status bar, darkened at the top and fading
// to black at the foot, where the name and the actions sit.
@Composable
private fun ArtistHero(
    state: ArtistState,
    height: Dp,
    listState: LazyListState,
    moving: Boolean,
    following: Boolean,
    playing: PlayingNow,
    actions: ArtistActions,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(Palette.gray900),
    ) {
        HeroBackdrop(
            videoUrl = state.videoUrl,
            imageUrl = state.photoUrl,
            listState = listState,
            heroHeight = height,
            parallax = 0.4f,
            playing = moving,
            modifier = Modifier.matchParentSize(),
        )
        Box(Modifier.matchParentSize().background(HeroShade))
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            ArtistName(state.name, state.logoUrl)
            HeroActions(
                songs = state.topSongs.valueOrNull.orEmpty(),
                canFollow = state.artist is Loadable.Loaded,
                following = following,
                playing = playing,
                actions = actions,
                modifier = Modifier.padding(top = Spacing.s2),
            )
        }
    }
}

// The artist's name logo, fitted inside 300 × 100 at its own shape (about its height kept while it
// loads). Without one, or if it fails, the name in type: big and bold, smaller for long names.
@Composable
private fun ArtistName(name: String, logoUrl: String?) {
    var logo by remember(logoUrl) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val heading = Modifier.semantics { heading() }
    if (logoUrl == null || logo is AsyncImagePainter.State.Error) {
        Text(
            text = name,
            style = MaterialTheme.typography.displayLarge.copy(lineHeight = 0.98.em),
            color = Palette.white,
            textAlign = TextAlign.Center,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 36.sp, maxFontSize = 60.sp, stepSize = 2.sp),
            modifier = heading.fillMaxWidth(),
        )
    } else {
        AsyncImage(
            model = logoUrl,
            contentDescription = name,
            onState = { logo = it },
            modifier = heading
                .widthIn(max = 300.dp)
                .heightIn(min = if (logo is AsyncImagePainter.State.Success) 0.dp else 80.dp, max = 100.dp),
        )
    }
}

// Follow, Shuffle and Play (the top songs), centred under the name.
@Composable
private fun HeroActions(
    songs: List<Track>,
    canFollow: Boolean,
    following: Boolean,
    playing: PlayingNow,
    actions: ArtistActions,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val playingHere = playing.isPlaying && songs.any { it.id == playing.trackId }
    val hasSongs = songs.isNotEmpty()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (following) {
            FollowingBadge()
        } else {
            OutlinedButton(
                onClick = {
                    haptics.toggle(on = true)
                    actions.onFollow()
                },
                enabled = canFollow,
                border = BorderStroke(1.dp, Palette.borderStrong),
                contentPadding = PaddingValues(horizontal = 18.dp),
                modifier = Modifier.height(44.dp),
            ) {
                HeroLabel(R.drawable.ic_add, stringResource(R.string.artist_follow))
            }
        }
        FilledTonalIconButton(
            onClick = {
                haptics.tap()
                actions.onShuffle()
            },
            enabled = hasSongs,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Palette.white.copy(alpha = 0.14f),
                contentColor = Palette.white,
                disabledContainerColor = Palette.white.copy(alpha = 0.08f),
                disabledContentColor = Palette.white.copy(alpha = 0.38f),
            ),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(painterResource(R.drawable.ic_shuffle), stringResource(R.string.artist_shuffle))
        }
        FilledIconButton(
            onClick = {
                haptics.thud()
                actions.onPlay()
            },
            enabled = hasSongs,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
            ),
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                painter = painterResource(if (playingHere) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                contentDescription = stringResource(if (playingHere) R.string.artist_pause else R.string.artist_play),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

// There's no unfollow on the server yet, so once followed it's a state rather than a button.
@Composable
private fun FollowingBadge() {
    val label = stringResource(R.string.artist_following)
    Surface(
        shape = CircleShape,
        color = Palette.white.copy(alpha = 0.14f),
        contentColor = Palette.white,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        Row(
            modifier = Modifier.height(44.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroLabel(R.drawable.ic_check, label)
        }
    }
}

@Composable
private fun HeroLabel(@DrawableRes icon: Int, text: String) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(6.dp))
    Text(text, style = MaterialTheme.typography.labelLarge)
}

@Preview(heightDp = 900)
@Composable
private fun ArtistContentPreview() {
    PreviewSurface {
        ArtistContent(
            state = ArtistSamples.loaded,
            following = false,
            playing = PlayingNow(ArtistSamples.topSongs[1].id, isPlaying = true),
            actions = ArtistActions(),
        )
    }
}
