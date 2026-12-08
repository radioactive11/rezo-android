package com.radioactive11.rezo.ui.search

import android.app.Application
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.TrendingAlbum
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.GenreColors
import com.radioactive11.rezo.ui.components.Loadable
import com.radioactive11.rezo.ui.components.PlayingIndicator
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.TrackListSkeleton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.oklch
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuAlbum
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import java.time.Duration
import java.time.Instant

// A genre's chart (handoff 06_genre_23c, iOS 23c), from Route.Genre. [name] and [imageUrl] (its #1
// album's cover) let the header show before the chart loads.
@Composable
fun GenreScreen(id: String, name: String, imageUrl: String?, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as Application
    val model = viewModel { GenreViewModel(app, id, name) }
    val state by model.state.collectAsStateWithLifecycle()
    val playing by model.playing.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val menus = LocalItemMenus.current
    GenreContent(
        genreId = id,
        name = name,
        imageUrl = imageUrl,
        state = state,
        playing = playing,
        actions = remember(model, navigator, menus) {
            GenreActions(
                onBack = { navigator.back() },
                onPlay = model::playTop,
                onShuffle = model::shuffleTop,
                onPlayAlbum = model::playAlbum,
                onOpenAlbum = { navigator.open(Route.Album(it.amId, it.name)) },
                onRetry = { model.load() },
                onRefresh = { model.load(again = true) },
                // The Search tab's first page (from another tab, it switches to Search).
                onBackToExplore = { navigator.open(Route.Search) },
                onAlbumMenu = { menus.open(MenuSubject.Album(MenuAlbum.of(it))) },
            )
        },
        modifier = modifier,
    )
}

// What a genre page's taps do. The defaults do nothing, for previews and screenshots.
class GenreActions(
    val onBack: () -> Unit = {},
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onPlayAlbum: (TrendingAlbum) -> Unit = {},
    val onOpenAlbum: (TrendingAlbum) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onBackToExplore: () -> Unit = {},
    // An album's long-press menu (handoff 11). Null: no menus (previews).
    val onAlbumMenu: ((TrendingAlbum) -> Unit)? = null,
)

/**
 * Draws a genre page: a header in the genre's colour with its top three covers fanned out, running
 * up under the status bar; Play and Shuffle; the top 10 as big cards and #11–50 as rows. Each album
 * opens its page; its own button plays it. The top bar turns solid, with the genre's name, once
 * the header has scrolled away.
 */
@Composable
fun GenreContent(
    genreId: String,
    name: String,
    imageUrl: String?,
    state: GenreState,
    playing: NowPlaying,
    actions: GenreActions,
    modifier: Modifier = Modifier,
    list: LazyListState = rememberLazyListState(),
    now: Instant = Instant.now(),
) {
    val topBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TOP_BAR_HEIGHT
    val topBarPx = with(LocalDensity.current) { topBar.roundToPx() }
    var headerPx by remember { mutableIntStateOf(0) }
    val solid by remember(topBarPx) {
        derivedStateOf {
            list.firstVisibleItemIndex > 0 || (headerPx > 0 && list.firstVisibleItemScrollOffset > headerPx - topBarPx)
        }
    }
    val albums = state.albums.valueOrNull
    val fromHere = albums.orEmpty().any { it.amId == playing.albumId }

    Box(modifier.fillMaxSize()) {
        val refresh = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = actions.onRefresh,
            state = refresh,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refresh,
                    isRefreshing = state.refreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = topBar),
                )
            },
        ) {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.s10)) {
                item(key = "header", contentType = "header") {
                    val covers = if (albums == null) {
                        // Only the middle one, the #1 cover the route brought, until the chart loads.
                        FanCovers(listOf(imageUrl), sides = false)
                    } else {
                        FanCovers(albums.take(3).map { it.image }, sides = true)
                    }
                    GenreHeader(genreId, name, state.parentName, covers, Modifier.onSizeChanged { headerPx = it.height })
                }
                item(key = "play", contentType = "play") {
                    GenrePlayButtons(
                        count = state.top.size,
                        fromHere = fromHere,
                        isPlaying = playing.isPlaying,
                        loading = state.loading,
                        onPlay = actions.onPlay,
                        onShuffle = actions.onShuffle,
                        modifier = Modifier.padding(top = Spacing.s6),
                    )
                }
                chart(name, state, playing, now, actions)
            }
        }
        DetailTopBar(title = name, onBack = actions.onBack, solid = solid)
    }
}

// The top bar's own height, under the status bar (Material's small top app bar).
private val TOP_BAR_HEIGHT = 64.dp

// The page under the Play row: the chart, or its loading, empty or error state.
private fun LazyListScope.chart(name: String, state: GenreState, playing: NowPlaying, now: Instant, actions: GenreActions) {
    when (val albums = state.albums) {
        Loadable.Loading -> item(key = "loading", contentType = "loading") {
            TrackListSkeleton(rows = 7, showNumber = true, modifier = Modifier.padding(top = 26.dp))
        }
        Loadable.Failed -> item(key = "failed", contentType = "message") {
            ErrorState(title = stringResource(R.string.search_genre_error_title, name), onRetry = actions.onRetry)
        }
        is Loadable.Loaded -> if (albums.value.isEmpty()) {
            item(key = "empty", contentType = "message") {
                EmptyState(
                    title = stringResource(R.string.search_genre_empty_title, name),
                    message = stringResource(R.string.search_genre_empty_message),
                    icon = R.drawable.ic_album,
                    actionLabel = stringResource(R.string.search_genre_back_to_explore),
                    onAction = actions.onBackToExplore,
                )
            }
        } else {
            ranked(albums.value, state, playing, now, actions)
        }
    }
}

// The top 10 as cards, then #11–50 as rows.
private fun LazyListScope.ranked(albums: List<TrendingAlbum>, state: GenreState, playing: NowPlaying, now: Instant, actions: GenreActions) {
    val top = state.top
    item(key = "top-header", contentType = "header") {
        Row(
            Modifier.fillMaxWidth().padding(top = 26.dp - Spacing.s4).heightIn(min = Sizes.touchTarget).padding(horizontal = Spacing.screenEdge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_genre_top, top.size),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            updatedAgo(state.refreshedAt, now)?.let { updated ->
                Text(updated, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    item(key = "top", contentType = "top") {
        Shelf(modifier = Modifier.padding(top = Spacing.s2)) {
            itemsIndexed(top, key = { _, album -> album.amId }) { index, album ->
                TopAlbumCard(
                    album = album,
                    rank = index + 1,
                    current = album.amId == playing.albumId,
                    isPlaying = playing.isPlaying,
                    loading = state.loading == GenreLoad.Album(album.amId),
                    onOpen = { actions.onOpenAlbum(album) },
                    onPlay = { actions.onPlayAlbum(album) },
                    onLongClick = actions.onAlbumMenu?.let { menu -> { menu(album) } },
                )
            }
        }
    }
    if (albums.size > GenreState.TOP_LENGTH) {
        val rest = albums.drop(GenreState.TOP_LENGTH)
        item(key = "rest-header", contentType = "header") {
            SectionHeader(
                title = stringResource(R.string.search_genre_rest, GenreState.TOP_LENGTH + 1, albums.size),
                modifier = Modifier.padding(top = Spacing.s7),
            )
        }
        itemsIndexed(rest, key = { _, album -> "rest-${album.amId}" }, contentType = { _, _ -> "row" }) { index, album ->
            val current = album.amId == playing.albumId
            TrackRow(
                title = album.name,
                subtitle = album.artistName,
                onClick = { actions.onOpenAlbum(album) },
                onLongClick = actions.onAlbumMenu?.let { menu -> { menu(album) } },
                artworkUrl = album.image,
                number = GenreState.TOP_LENGTH + index + 1,
                isCurrent = current,
                isPlaying = playing.isPlaying,
                showDivider = index != rest.lastIndex,
                trailing = {
                    AlbumPlayButton(
                        title = album.name,
                        on = current && playing.isPlaying,
                        loading = state.loading == GenreLoad.Album(album.amId),
                        onImage = false,
                        onClick = { actions.onPlayAlbum(album) },
                    )
                },
            )
        }
    }
}

// "Updated 2 hours ago", from when the server copied the chart.
@Composable
private fun updatedAgo(refreshedAt: Instant?, now: Instant): String? {
    refreshedAt ?: return null
    val minutes = Duration.between(refreshedAt, now).toMinutes().coerceAtLeast(0).toInt()
    return when {
        minutes < 1 -> stringResource(R.string.search_genre_updated_now)
        minutes < 60 -> pluralStringResource(R.plurals.search_genre_updated_minutes, minutes, minutes)
        minutes < 60 * 24 -> (minutes / 60).let { pluralStringResource(R.plurals.search_genre_updated_hours, it, it) }
        else -> (minutes / (60 * 24)).let { pluralStringResource(R.plurals.search_genre_updated_days, it, it) }
    }
}

// The covers fanned out in the header, #1 first. [sides] is false while loading, when only the
// middle one shows; once loaded, a missing #2 or #3 shows as an empty square.
private class FanCovers(val urls: List<String?>, val sides: Boolean)

/**
 * The header: the genre's colour from the top, fading to black, with its top three covers fanned
 * out (#2 left, #3 right, tilted out and a little lower; #1 in front in the middle), then what it
 * sits under and its name, which wraps rather than being cut short.
 */
@Composable
private fun GenreHeader(genreId: String, name: String, parentName: String?, covers: FanCovers, modifier: Modifier = Modifier) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hue = GenreColors.hue(genreId)
    val light = remember(hue) { oklch(0.58, 0.17, hue) }
    val deep = remember(hue) { oklch(0.34, 0.12, hue + 20) }
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = statusBar + 376.dp)
            .clipToBounds()
            .drawBehind {
                // An ellipse 120% of the width and 85% of the height across, centred at the top:
                // a circle squashed to that shape.
                val across = size.width * 1.2f
                val down = size.height * 0.85f
                val top = Offset(size.width / 2, 0f)
                val brush = Brush.radialGradient(0f to light, 0.55f to deep, 1f to Color.Black, center = top, radius = across)
                scale(scaleX = 1f, scaleY = down / across, pivot = top) {
                    drawRect(brush, size = Size(size.width, size.height * across / down))
                }
            },
    ) {
        CoverFan(covers, Modifier.align(Alignment.TopCenter).padding(top = statusBar + 72.dp))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = Spacing.s8, end = Spacing.s8, top = statusBar + 252.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s3),
        ) {
            // Holds its line while the parent is still unknown, so the title doesn't jump.
            Text(
                text = parentName.orEmpty().uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em),
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.035).em,
                    lineBreak = LineBreak.Heading,
                    shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 4f), 32f),
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

@Composable
private fun CoverFan(covers: FanCovers, modifier: Modifier = Modifier) {
    // Drawn left, right, then middle, so #1 is in front. Decoration: TalkBack skips the covers.
    Box(modifier.fillMaxWidth().height(200.dp)) {
        if (covers.sides) {
            FanCover(covers.urls.getOrNull(1), size = 132, x = -104, y = 26, turn = -14f)
            FanCover(covers.urls.getOrNull(2), size = 132, x = 104, y = 26, turn = 14f)
        }
        FanCover(covers.urls.getOrNull(0), size = 168, x = 0, y = 0, turn = 0f)
    }
}

@Composable
private fun BoxScope.FanCover(url: String?, size: Int, x: Int, y: Int, turn: Float) {
    val shape = RoundedCornerShape(16.dp)
    Artwork(
        url = url,
        contentDescription = null,
        shape = shape,
        placeholderColor = Color.White.copy(alpha = 0.1f),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(x = x.dp, y = y.dp)
            .rotate(turn)
            // An empty slot is see-through, so a shadow would show through it.
            .then(if (url != null) Modifier.shadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black) else Modifier)
            .size(size.dp),
    )
}

/**
 * Play and Shuffle under the header (genre handoff, "Play rules"): Play runs the top 10, and turns
 * into Pause (or Resume, when paused) while an album from this page is on. A spinner shows while a
 * button's songs load. Both are off until there's a chart, and the line under them says what they
 * do.
 */
@Composable
private fun GenrePlayButtons(
    count: Int,
    fromHere: Boolean,
    isPlaying: Boolean,
    loading: GenreLoad?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val enabled = count > 0
    val (playIcon, playText) = when {
        fromHere && isPlaying -> R.drawable.ic_pause_filled to R.string.components_pause
        fromHere -> R.drawable.ic_play_arrow_filled to R.string.search_genre_resume
        else -> R.drawable.ic_play_arrow_filled to R.string.components_play
    }
    val playLabel = if (fromHere) stringResource(playText) else stringResource(R.string.search_genre_play_top, count)
    val shuffleLabel = stringResource(R.string.search_genre_shuffle_top, count)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s5)) {
            Button(
                onClick = {
                    haptics.thud()
                    onPlay()
                },
                enabled = enabled,
                modifier = Modifier.weight(1f).height(Sizes.actionButtonHeight).semantics { contentDescription = playLabel },
            ) {
                ButtonContent(loading == GenreLoad.Top, playIcon, stringResource(playText))
            }
            FilledTonalButton(
                onClick = {
                    haptics.thud()
                    onShuffle()
                },
                enabled = enabled,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Palette.surfaceActive, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(Sizes.actionButtonHeight).semantics { contentDescription = shuffleLabel },
            ) {
                ButtonContent(loading == GenreLoad.Shuffle, R.drawable.ic_shuffle, stringResource(R.string.components_shuffle))
            }
        }
        if (enabled) {
            Text(
                text = if (count == 1) {
                    stringResource(R.string.search_genre_caption_one)
                } else {
                    stringResource(R.string.search_genre_caption, count)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = Spacing.s8, end = Spacing.s8, top = 9.dp),
            )
        }
    }
}

// A button's icon and word, or a spinner in their place while its songs load.
@Composable
private fun ButtonContent(loading: Boolean, @DrawableRes icon: Int, text: String) {
    if (loading) {
        CircularProgressIndicator(Modifier.size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
    } else {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * One of the top 10: the cover (with its own play button over the corner) and, under it, the rank,
 * title and artist. Tapping anything but the button opens the album; TalkBack reads the card as one
 * item ("Number 3, Mirrorball, KAROL G") with Play as an extra action.
 */
@Composable
private fun TopAlbumCard(
    album: TrendingAlbum,
    rank: Int,
    current: Boolean,
    isPlaying: Boolean,
    loading: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Radius.tile)
    val on = current && isPlaying
    val description = stringResource(R.string.search_genre_album, rank, album.name, album.artistName)
    val status = when {
        !current -> null
        isPlaying -> stringResource(R.string.components_now_playing)
        else -> stringResource(R.string.search_genre_paused)
    }
    val playAction = stringResource(if (on) R.string.search_pause_named else R.string.search_play_named, album.name)
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.width(CARD_SIZE)) {
        Column(
            Modifier
                .clip(RoundedCornerShape(Radius.md))
                .combinedClickable(role = Role.Button, onClick = onOpen, onLongClick = onLongClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    status?.let { stateDescription = it }
                    customActions = listOf(CustomAccessibilityAction(playAction) { onPlay(); true })
                },
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Box(Modifier.size(CARD_SIZE)) {
                Artwork(album.image, contentDescription = null, shape = shape, modifier = Modifier.matchParentSize())
                if (current) NowPlayingVeil(isPlaying, shape)
            }
            Row(Modifier.padding(bottom = Spacing.s2), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.05).em,
                    ),
                    color = if (current) accent else MaterialTheme.colorScheme.onSurface,
                )
                Column(Modifier.padding(top = 1.dp)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        color = if (current) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = album.artistName,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Over the cover's bottom-right corner, outside the card's tap area so it plays rather than
        // opening the album.
        AlbumPlayButton(
            title = album.name,
            on = on,
            loading = loading,
            onImage = true,
            onClick = onPlay,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = CARD_SIZE - 36.dp - Spacing.s4, end = Spacing.s4),
        )
    }
}

private val CARD_SIZE = 168.dp

// Over the current album's cover: a dark veil with an orange ring, and moving bars while it plays
// (a pause sign while it's paused).
@Composable
private fun BoxScope.NowPlayingVeil(isPlaying: Boolean, shape: RoundedCornerShape) {
    Box(
        Modifier
            .matchParentSize()
            .background(Palette.artworkVeil, shape)
            .border(2.dp, MaterialTheme.colorScheme.primary, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (isPlaying) {
            PlayingIndicator(isPlaying = true, color = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Icon(painterResource(R.drawable.ic_pause_filled), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * An album's own play button: on a cover ([onImage], a dark see-through circle) or at the end of a
 * row (a faint circle that turns orange while the album plays). A spinner while its songs load;
 * tapping it again then cancels.
 */
@Composable
private fun AlbumPlayButton(
    title: String,
    on: Boolean,
    loading: Boolean,
    onImage: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val label = when {
        loading -> stringResource(R.string.search_genre_loading_album, title)
        on -> stringResource(R.string.search_pause_named, title)
        else -> stringResource(R.string.search_play_named, title)
    }
    val container = when {
        onImage -> Palette.black.copy(alpha = 0.5f)
        on -> MaterialTheme.colorScheme.primary
        else -> Palette.surfaceActive
    }
    val content = if (on && !onImage) Palette.black else Color.White
    FilledIconButton(
        onClick = {
            haptics.tap()
            onClick()
        },
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = content),
        modifier = modifier.size(if (onImage) 36.dp else 34.dp).semantics { contentDescription = label },
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), color = content, strokeWidth = 2.dp)
        } else {
            Icon(
                painterResource(if (on) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun GenrePreview() {
    ScreenPreview {
        GenreContent(
            genreId = "14",
            name = "Pop",
            imageUrl = null,
            state = GenreState(Loadable.Loaded(SearchSamples.chart("Pop")), Instant.now().minusSeconds(7_200), "Music"),
            playing = NowPlaying(albumId = "Pop-2", isPlaying = true),
            actions = GenreActions(),
        )
    }
}
