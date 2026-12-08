package com.radioactive11.rezo.ui.home

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Artist
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkShape
import com.radioactive11.rezo.ui.components.BackButton
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.Skeleton
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.library.CompactSearchField
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

private const val MIN_PICKS = PickArtistsState.MIN_PICKS

// The tray's height, which the grid leaves room for at the bottom.
private val TrayHeight = 88.dp

/**
 * Pick artists (rezo-web's onboarding, on a phone): "Who do you love listening to?", a search
 * field that stays at the top, and a grid of round photos to tap. Each pick slides similar artists
 * in after it ("Like Dua Lipa" under them for a moment). The tray at the bottom counts to six and
 * holds Continue, which saves the picks behind "Building your home" and goes back to Home.
 *
 * Opened from Home (or Following) while you follow no one, so it has a back arrow where the web's
 * first-run screen has "Skip for now".
 */
@Composable
fun PickArtistsScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as Application
    val model: PickArtistsViewModel = viewModel { PickArtistsViewModel(app) }
    val state by model.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val haptics = rememberHaptics()

    // Saved: back to where it was opened from, which now shows the picks.
    LaunchedEffect(state.done) { if (state.done) navigator.back() }
    // No leaving halfway through saving.
    BackHandler(enabled = state.finishing != null) {}

    PickArtistsContent(
        state = state,
        onBack = { navigator.back() },
        onQuery = model::setQuery,
        onToggle = {
            haptics.select()
            model.toggle(it)
        },
        onRetrySearch = model::retrySearch,
        onContinue = {
            haptics.tap()
            model.finish()
        },
        modifier = modifier,
    )
}

/** Draws Pick artists from plain [state], for the app, previews and screenshot tests. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickArtistsContent(
    state: PickArtistsState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (Artist) -> Unit,
    onRetrySearch: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The artists on "Building your home", kept while it fades out.
    var finishingWith by remember { mutableStateOf<List<Artist>>(emptyList()) }
    state.finishing?.let { finishingWith = it }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = TrayHeight + Spacing.s8),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                fullWidth("intro") { Intro() }
                stickyHeader(key = "search", contentType = "search") { SearchRow(state.query, onQuery) }
                if (state.searching) searchResults(state, onToggle, onRetrySearch) else picks(state, onToggle)
            }
        }

        PickTray(
            count = state.picked.size,
            error = state.saveError,
            onContinue = onContinue,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        AnimatedVisibility(
            visible = state.finishing != null,
            enter = fadeIn(tween(Motion.BASE)),
            exit = fadeOut(tween(Motion.BASE)),
        ) {
            FinishingOverlay(artists = finishingWith, note = state.finishNote)
        }
    }
}

// "Who do you love listening to?" and how it works.
@Composable
private fun Intro() {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.s4, start = Spacing.s4, end = Spacing.s4), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.home_pick_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.home_pick_message, MIN_PICKS),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

// The search field, pinned to the top once the intro has scrolled away. The page fades out under it.
@Composable
private fun SearchRow(query: String, onQuery: (String) -> Unit) {
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0.7f to background, 1f to Color.Transparent))
            .padding(top = Spacing.s4, bottom = Spacing.s7),
    ) {
        CompactSearchField(
            value = query,
            onValueChange = onQuery,
            placeholder = stringResource(R.string.home_pick_search),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// The grid: artists, and grey circles where a pick's suggestions are loading.
private fun LazyGridScope.picks(state: PickArtistsState, onToggle: (Artist) -> Unit) {
    items(state.grid, key = { it.key }, contentType = { if (it is PickCell.Loading) "loading" else "artist" }) { cell ->
        when (cell) {
            is PickCell.Loading -> SkeletonTile(Modifier.animateItem())
            is PickCell.Artist -> state.known[cell.id]?.let { artist ->
                PickTile(
                    artist = artist,
                    selected = state.isPicked(artist.amId),
                    suggestedFrom = state.suggestedFrom[artist.amId],
                    onToggle = { onToggle(artist) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

// What a search found, or why there's nothing. While the next search loads, the last results stay,
// dimmed, rather than flashing away.
private fun LazyGridScope.searchResults(state: PickArtistsState, onToggle: (Artist) -> Unit, onRetry: () -> Unit) {
    val query = state.query.trim()
    val settled = state.settledSearch
    val stale = state.search?.takeIf { state.searchLoading && !it.failed }?.artists.orEmpty()
    when {
        settled?.failed == true -> fullWidth("search-failed") {
            ErrorState(title = stringResource(R.string.home_pick_search_failed), message = null, onRetry = onRetry, modifier = Modifier.padding(top = Spacing.s9))
        }
        settled != null && settled.artists.isEmpty() -> fullWidth("search-empty") {
            EmptyState(
                title = stringResource(R.string.home_pick_no_match, query),
                message = stringResource(R.string.home_pick_no_match_message),
                icon = R.drawable.ic_search,
                modifier = Modifier.padding(top = Spacing.s9),
            )
        }
        settled == null && stale.isEmpty() -> items(6, key = { "search-loading-$it" }, contentType = { "loading" }) { SkeletonTile() }
        else -> {
            val artists = settled?.artists ?: stale
            if (settled != null) {
                fullWidth("search-count") {
                    Text(
                        text = pluralStringResource(R.plurals.home_pick_results, artists.size, artists.size, query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            items(artists, key = { "result:${it.amId}" }, contentType = { "artist" }) { artist ->
                PickTile(
                    artist = artist,
                    selected = state.isPicked(artist.amId),
                    suggestedFrom = null,
                    onToggle = { onToggle(artist) },
                    modifier = Modifier.alpha(if (settled == null) 0.4f else 1f),
                )
            }
        }
    }
}

// Something that spans the whole row: the intro, a message.
private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "full") { content() }
}

/**
 * An artist to pick: their round photo, their name, and their genre (or "Like …" in orange for a
 * fresh suggestion). Picked, the photo shrinks a touch and darkens, an orange ring goes round it and
 * a tick pops in.
 */
@Composable
private fun PickTile(artist: Artist, selected: Boolean, suggestedFrom: String?, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val scale by animateFloatAsState(if (selected) 0.96f else 1f, Motion.rezo(Motion.BASE), label = "tile scale")
    val dim by animateFloatAsState(if (selected) 0.38f else 0.08f, Motion.rezo(Motion.SLOW), label = "tile dim")
    val picked by animateFloatAsState(if (selected) 1f else 0f, Motion.rezo(Motion.BASE), label = "tile picked")
    val subtitleColor by animateColorAsState(
        targetValue = if (suggestedFrom != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(600),
        label = "tile subtitle",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { scaleX = scale; scaleY = scale }) {
            Box(Modifier.matchParentSize().alpha(picked).border(2.dp, accent, CircleShape))
            Box(Modifier.matchParentSize().padding(5.dp).clip(CircleShape)) {
                Artwork(
                    url = artist.image?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    shape = ArtworkShape.Circle,
                    fallbackIcon = R.drawable.ic_person,
                    modifier = Modifier.matchParentSize(),
                )
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = dim)))
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(36.dp)
                    .graphicsLayer {
                        val size = 0.3f + 0.7f * picked
                        scaleX = size
                        scaleY = size
                        alpha = picked
                    }
                    .background(Palette.black, CircleShape)
                    .padding(3.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_check), null, tint = Palette.black, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = artist.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.s5),
        )
        Text(
            // A space keeps the rows lined up when there's no genre.
            text = suggestedFrom?.let { stringResource(R.string.home_pick_like, it) } ?: artist.genreNames?.firstOrNull() ?: " ",
            style = MaterialTheme.typography.bodySmall,
            color = subtitleColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.s1),
        )
    }
}

// A grey tile while a suggestion (or a search) loads.
@Composable
private fun SkeletonTile(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Skeleton(Modifier.fillMaxWidth().aspectRatio(1f).padding(5.dp), CircleShape)
        Skeleton(Modifier.padding(top = 14.dp).width(72.dp).height(12.dp))
        Skeleton(Modifier.padding(top = Spacing.s4).width(48.dp).height(10.dp))
    }
}

/**
 * The bar along the bottom: "3/6", what's left to do (or why saving failed, in red), six short
 * segments that fill in orange and turn white at six, and Continue, which wakes up at six.
 */
@Composable
private fun PickTray(count: Int, error: String?, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val ready = count >= MIN_PICKS
    val status = when {
        count == 0 -> stringResource(R.string.home_pick_start, MIN_PICKS)
        count < MIN_PICKS -> pluralStringResource(R.plurals.home_pick_to_go, MIN_PICKS - count, MIN_PICKS - count)
        count == MIN_PICKS -> stringResource(R.string.home_pick_enough)
        else -> pluralStringResource(R.plurals.home_pick_count, count, count)
    }
    val spokenCount = stringResource(R.string.home_pick_count_spoken, count, MIN_PICKS)
    Column(modifier.fillMaxWidth().background(Palette.gray950.copy(alpha = 0.96f))) {
        HorizontalDivider(thickness = 1.dp, color = Palette.borderSubtle)
        Row(
            Modifier.fillMaxWidth().heightIn(min = TrayHeight).padding(horizontal = Spacing.screenEdge, vertical = Spacing.s5),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s7),
        ) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                    Text(
                        text = buildAnnotatedString {
                            append(count.toString())
                            withStyle(SpanStyle(color = Palette.gray500)) { append("/$MIN_PICKS") }
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = spokenCount },
                    )
                    Text(
                        text = error ?: status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(Spacing.s4))
                PickProgress(count)
            }
            Button(onClick = onContinue, enabled = ready, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                Text(stringResource(R.string.home_pick_continue), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Icon(painterResource(R.drawable.ic_arrow_forward), null, Modifier.size(ButtonDefaults.IconSize))
            }
        }
    }
}

// Six short segments: orange as you pick, all white once there are six.
@Composable
private fun PickProgress(count: Int) {
    val accent = MaterialTheme.colorScheme.primary
    val colour by animateColorAsState(if (count >= MIN_PICKS) Color.White else accent, tween(Motion.BASE), label = "progress colour")
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        repeat(MIN_PICKS) { i ->
            // Fill left to right when several change at once.
            val fill by animateFloatAsState(
                targetValue = if (i < count) 1f else 0f,
                animationSpec = tween(320, delayMillis = i * 30, easing = Motion.EaseOut),
                label = "progress $i",
            )
            Box(Modifier.width(22.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.gray700)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(colour))
            }
        }
    }
}

// "Building your home" over everything while the picks save: their faces overlapping, a spinner,
// and who couldn't be added once that's known. Taps don't reach the page behind.
@Composable
private fun FinishingOverlay(artists: List<Artist>, note: String?) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .pointerInput(Unit) { detectTapGestures {} }
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(horizontal = Spacing.s8), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy((-16).dp), modifier = Modifier.clearAndSetSemantics {}) {
                artists.take(6).forEach { artist ->
                    Box(Modifier.size(72.dp).background(Palette.black, CircleShape).padding(3.dp)) {
                        Artwork(
                            url = artist.image?.takeIf { it.isNotBlank() },
                            contentDescription = null,
                            shape = ArtworkShape.Circle,
                            fallbackIcon = R.drawable.ic_person,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.home_pick_building),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 28.dp),
            )
            Row(
                Modifier.padding(top = Spacing.s4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, strokeWidth = 2.dp)
                Text(
                    text = stringResource(R.string.home_pick_mixing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = note != null, enter = fadeIn(tween(Motion.BASE))) {
                Text(
                    text = note.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.gray400,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.s8),
                )
            }
        }
    }
}

@Preview(heightDp = 900)
@Composable
private fun PickArtistsPreview() {
    val starters = StarterArtists.all
    PreviewSurface {
        PickArtistsContent(
            state = PickArtistsState(picked = starters.take(4).map { it.amId }, suggestedFrom = mapOf(starters[5].amId to starters[0].title)),
            onBack = {},
            onQuery = {},
            onToggle = {},
            onRetrySearch = {},
            onContinue = {},
        )
    }
}
