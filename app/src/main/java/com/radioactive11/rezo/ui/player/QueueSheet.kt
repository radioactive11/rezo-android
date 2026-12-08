package com.radioactive11.rezo.ui.player

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.player.QueueItem
import com.radioactive11.rezo.player.QueueState
import com.radioactive11.rezo.player.RepeatMode
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.components.ToastPill
import com.radioactive11.rezo.ui.components.ToastVisuals
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.menus.LocalItemMenus
import com.radioactive11.rezo.ui.menus.MenuSubject
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The queue, as a Material bottom sheet over Now Playing (the iPhone app's QueueSheet): shuffle and
 * repeat, then the songs played so far this session ("Played", above: it opens with the last one
 * peeking out, tap one to go back to it), what's playing, the songs the user queued ("In your queue": drag the handle to
 * reorder, swipe or ✕ to remove), the rest of the list it's playing from ("Next from …"), the
 * autoplay switch and autoplay's similar songs (+ moves one into the user's queue). Tap a song to
 * skip to it. A removed song can be put back with Undo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(onDismiss: () -> Unit) {
    val player = AppGraph.player
    val queue by player.queue.collectAsStateWithLifecycle()
    val state by player.state.collectAsStateWithLifecycle()
    // Straight to full height: a queue is a long list.
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    // The sheet covers the app's notices, so its own Undo shows inside it.
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removed = stringResource(R.string.player_queue_removed)
    val undo = stringResource(R.string.components_undo)
    val menus = LocalItemMenus.current

    // The app's notices (from a song's menu: "Removed from queue", "Added to Liked songs") would
    // show behind this sheet, so new ones show inside it too.
    LaunchedEffect(snackbar) {
        AppGraph.notices.current.drop(1).filterNotNull().collectLatest { notice ->
            snackbar.currentSnackbarData?.dismiss()
            val result = if (notice.busy) {
                // The spinner stays until the result replaces it (or its time runs out).
                withTimeoutOrNull(notice.durationMs) {
                    snackbar.showSnackbar(ToastVisuals(notice.text, actionLabel = null, busy = true))
                }
            } else {
                snackbar.showSnackbar(
                    notice.text,
                    actionLabel = if (notice.undo != null) undo else null,
                    duration = SnackbarDuration.Short,
                )
            }
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = SheetColor,
        contentColor = Color.White,
    ) {
        Box {
            QueueContent(
                queue = queue,
                isPlaying = state.isPlaying,
                findingMore = state.findingMore,
                actions = QueueActions(
                    onToggle = player::toggle,
                    onPlayPlayed = player::jumpToPlayed,
                    onPlayQueued = player::jumpToQueued,
                    onPlayRemaining = player::jumpToRemaining,
                    onPlaySuggested = player::jumpToSuggested,
                    onRemove = { id ->
                        val putBack = player.removeFromQueue(id)
                        if (putBack != null) {
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val result = snackbar.showSnackbar(removed, actionLabel = undo, duration = SnackbarDuration.Short)
                                if (result == SnackbarResult.ActionPerformed) putBack()
                            }
                        }
                    },
                    onPromote = player::promote,
                    onMove = player::moveQueued,
                    onClear = player::clearQueued,
                    onToggleShuffle = player::toggleShuffle,
                    onCycleRepeat = player::cycleRepeat,
                    onSetAutoplay = player::setAutoplay,
                    onLongClick = { item -> menus.open(MenuSubject.Queued(item)) },
                    onNowPlayingLongClick = { track -> menus.open(MenuSubject.Song(track)) },
                    onPlayedLongClick = { track -> menus.open(MenuSubject.Song(track)) },
                ),
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(Spacing.s6)) { data ->
                ToastPill(data)
            }
        }
    }
}

// The sheet's colour, a step up from Now Playing behind it (the iPhone app's #18181B).
internal val SheetColor = Palette.gray850

// Songs already played are dimmed.
private const val PlayedAlpha = 0.6f

/** What the queue can do, as plain callbacks (previews and tests leave them empty). Ids are QueueItem ids. */
class QueueActions(
    val onToggle: () -> Unit = {},
    // A song in "Played": back to it.
    val onPlayPlayed: (String) -> Unit = {},
    val onPlayQueued: (String) -> Unit = {},
    val onPlayRemaining: (String) -> Unit = {},
    val onPlaySuggested: (String) -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onPromote: (String) -> Unit = {},
    // Positions within "In your queue".
    val onMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    val onClear: () -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onSetAutoplay: (Boolean) -> Unit = {},
    // A song's long-press menu (handoff 11). Null: none (previews).
    val onLongClick: ((QueueItem) -> Unit)? = null,
    // The song that's on gets the plain song menu: Play now and Remove from queue mean nothing for it.
    val onNowPlayingLongClick: ((Track) -> Unit)? = null,
    // So do the songs already played: they're not in the queue any more.
    val onPlayedLongClick: ((Track) -> Unit)? = null,
)

/** Draws the queue for [queue]: the header, shuffle and repeat, then the list of songs. */
@Composable
fun QueueContent(
    queue: QueueState,
    isPlaying: Boolean,
    findingMore: Boolean,
    actions: QueueActions,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    // "Played" (its heading and songs) comes first, above "Now playing". The sheet opens with only
    // the last played song showing above "Now playing", so there's a hint to scroll up for more.
    val playedItems = if (queue.history.isNotEmpty()) queue.history.size + 1 else 0
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (playedItems - 1).coerceAtLeast(0))
    val reorder = rememberReorderState(list)
    val listName = queue.contextName.ifEmpty { stringResource(R.string.player_queue_your_picks) }
    val showSuggestions = queue.suggested.isNotEmpty() || findingMore

    // Where "In your queue" starts in the list: after "Played", "Now playing" (heading and row) when
    // there's a song on, and the section's own heading.
    val upNextStart = playedItems + (if (queue.nowPlaying != null) 2 else 0) + 1
    reorder.movable = upNextStart until upNextStart + queue.upNext.size
    val move by rememberUpdatedState(actions.onMove)
    reorder.onMove = { from, to ->
        haptics.select()
        move(from, to)
    }

    // Text for the list's headings and notes (the list itself isn't a composable scope).
    val playedHeading = stringResource(R.string.player_queue_played)
    val nowPlayingHeading = stringResource(R.string.player_queue_now_playing)
    val emptyNote = stringResource(R.string.player_queue_empty)
    val remainingHeading = stringResource(if (queue.shuffle) R.string.player_shuffling else R.string.player_queue_next_from, listName)
    val endNote = stringResource(if (queue.autoplay) R.string.player_queue_end_autoplay else R.string.player_queue_end, listName)
    val suggestionsHeading = stringResource(R.string.player_suggestions)

    Column(modifier.fillMaxWidth()) {
        Header(queue)
        Row(
            Modifier.padding(horizontal = Spacing.screenEdge).padding(top = Spacing.s5, bottom = Spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            ModeChip(
                label = stringResource(R.string.player_queue_shuffle),
                icon = R.drawable.ic_shuffle,
                selected = queue.shuffle,
                onClick = {
                    haptics.toggle(!queue.shuffle)
                    actions.onToggleShuffle()
                },
            )
            ModeChip(
                label = stringResource(if (queue.repeat == RepeatMode.ONE) R.string.player_repeat_one else R.string.player_queue_repeat),
                icon = if (queue.repeat == RepeatMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                selected = queue.repeat != RepeatMode.OFF,
                onClick = {
                    haptics.select()
                    actions.onCycleRepeat()
                },
            )
        }

        // Room at the bottom for the Undo bar.
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 96.dp)) {
            // Played this session, oldest first, dimmed.
            if (queue.history.isNotEmpty()) {
                heading("played-heading", playedHeading)
                items(queue.history, key = { "played-${it.id}" }) { item ->
                    TrackRow(
                        title = item.track.title,
                        subtitle = item.track.artist,
                        onClick = {
                            haptics.tap()
                            actions.onPlayPlayed(item.id)
                        },
                        artworkUrl = item.track.image,
                        onLongClick = actions.onPlayedLongClick?.let { { it(item.track) } },
                        modifier = Modifier.alpha(PlayedAlpha).animateItem(),
                    )
                }
            }

            queue.nowPlaying?.let { current ->
                heading("now-heading", nowPlayingHeading)
                item(key = "now-${current.id}") {
                    TrackRow(
                        title = current.track.title,
                        subtitle = current.track.artist,
                        // Tapping the song that's on pauses or resumes it, as it does in a list.
                        onClick = {
                            haptics.tap()
                            actions.onToggle()
                        },
                        artworkUrl = current.track.image,
                        isCurrent = true,
                        isPlaying = isPlaying,
                        onLongClick = actions.onNowPlayingLongClick?.let { { it(current.track) } },
                    )
                }
            }

            // In your queue.
            item(key = "yours-heading") {
                Heading(stringResource(R.string.player_queue_yours)) {
                    if (queue.upNext.isNotEmpty()) {
                        TextButton(onClick = {
                            haptics.tap()
                            actions.onClear()
                        }) { Text(stringResource(R.string.player_queue_clear)) }
                    }
                }
            }
            if (queue.upNext.isEmpty()) {
                note("yours-empty", emptyNote)
            }
            itemsIndexed(queue.upNext, key = { _, item -> item.id }) { position, item ->
                val index = upNextStart + position
                val dragging = reorder.draggingIndex == index
                val moveUp = stringResource(R.string.player_queue_move_up)
                val moveDown = stringResource(R.string.player_queue_move_down)
                QueueRow(
                    item = item,
                    onLongClick = actions.onLongClick,
                    onPlay = { actions.onPlayQueued(item.id) },
                    onRemove = { actions.onRemove(item.id) },
                    swipeEnabled = reorder.draggingIndex == null,
                    modifier = Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (reorder.draggingIndex == index) reorder.draggingOffset else 0f }
                        .then(if (dragging) Modifier.shadow(8.dp, RoundedCornerShape(Radius.md)) else Modifier)
                        .then(if (dragging) Modifier else Modifier.animateItem())
                        .semantics {
                            // TalkBack can't drag, so it gets Move up / Move down instead.
                            customActions = listOfNotNull(
                                CustomAccessibilityAction(moveUp) { actions.onMove(position, position - 1); true }.takeIf { position > 0 },
                                CustomAccessibilityAction(moveDown) { actions.onMove(position, position + 1); true }
                                    .takeIf { position < queue.upNext.lastIndex },
                            )
                        },
                ) {
                    RowButton(
                        icon = R.drawable.ic_close,
                        label = stringResource(R.string.player_queue_remove, item.track.title),
                        onClick = { actions.onRemove(item.id) },
                    )
                    DragHandle(index = index, reorder = reorder)
                }
            }

            // Next from the list.
            if (queue.remaining.isNotEmpty() || (queue.contextName.isNotEmpty() && !showSuggestions)) {
                heading("remaining-heading", remainingHeading)
                itemsIndexed(queue.remaining, key = { _, item -> item.id }) { _, item ->
                    QueueRow(
                        item = item,
                        onLongClick = actions.onLongClick,
                        onPlay = { actions.onPlayRemaining(item.id) },
                        onRemove = { actions.onRemove(item.id) },
                        swipeEnabled = reorder.draggingIndex == null,
                        modifier = Modifier.animateItem(),
                    ) {
                        PromoteButton(item, actions)
                    }
                }
                if (queue.remaining.isEmpty()) {
                    note("remaining-end", endNote)
                }
            }

            // Autoplay: the switch, then its songs.
            item(key = "autoplay") {
                AutoplaySwitch(queue.autoplay) {
                    haptics.toggle(it)
                    actions.onSetAutoplay(it)
                }
            }
            if (showSuggestions) {
                heading("suggested-heading", suggestionsHeading)
                itemsIndexed(queue.suggested, key = { _, item -> item.id }) { _, item ->
                    QueueRow(
                        item = item,
                        onLongClick = actions.onLongClick,
                        onPlay = { actions.onPlaySuggested(item.id) },
                        onRemove = { actions.onRemove(item.id) },
                        swipeEnabled = reorder.draggingIndex == null,
                        modifier = Modifier.animateItem(),
                    ) {
                        PromoteButton(item, actions)
                    }
                }
                if (findingMore) {
                    item(key = "finding") {
                        Row(
                            Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.s5),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White.copy(alpha = 0.55f))
                            Text(
                                stringResource(R.string.player_finding_more),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }
}

// "Up next", and how many songs and minutes are left.
@Composable
private fun Header(queue: QueueState) {
    val upcoming = queue.upNext + queue.remaining + queue.suggested
    val lengths = upcoming.map { it.track.durationSec }
    val songs = pluralStringResource(R.plurals.player_queue_songs, upcoming.size, upcoming.size)
    val summary = if (upcoming.isNotEmpty() && lengths.all { it != null }) {
        stringResource(R.string.player_queue_summary, songs, (lengths.sumOf { it ?: 0.0 } / 60).roundToInt())
    } else {
        songs
    }
    Column(Modifier.padding(horizontal = Spacing.screenEdge).semantics(mergeDescendants = true) { heading() }) {
        Text(stringResource(R.string.player_up_next), style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(summary, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f))
    }
}

// Shuffle or Repeat: Material's filter chip, orange while on.
@Composable
private fun ModeChip(label: String, @DrawableRes icon: Int, selected: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Palette.surfaceActive,
            labelColor = Color.White,
            iconColor = Color.White,
            selectedContainerColor = Palette.accentSoft,
            selectedLabelColor = accent,
            selectedLeadingIconColor = accent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.Transparent,
            selectedBorderColor = Color.Transparent,
        ),
    )
}

// A section's small grey heading, with an optional action on the right ("Clear").
@Composable
private fun Heading(text: String, action: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = Spacing.screenEdge, end = Spacing.s4, top = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action()
    }
}

private fun LazyListScope.heading(key: String, text: String) {
    item(key = key) { Heading(text) }
}

// A line of small grey text in place of songs ("End of Saltwater Letters.").
private fun LazyListScope.note(key: String, text: String) {
    item(key = key) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.s4),
        )
    }
}

/**
 * A song in the queue. Tap it to skip to it; swipe it either way to take it out of the queue.
 * [trailing] holds its buttons.
 */
@Composable
private fun QueueRow(
    item: QueueItem,
    onLongClick: ((QueueItem) -> Unit)?,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    swipeEnabled: Boolean,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val haptics = rememberHaptics()
    val swipe = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        gesturesEnabled = swipeEnabled,
        onDismiss = {
            haptics.tap()
            onRemove()
        },
        backgroundContent = {
            val fromStart = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().background(Palette.danger.copy(alpha = 0.85f)).padding(horizontal = Spacing.s7),
                contentAlignment = if (fromStart) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.player_queue_remove_action),
                    tint = Color.Black,
                )
            }
        },
    ) {
        // A background of its own, so the red only shows where the row has moved away.
        Surface(color = SheetColor, contentColor = Color.White) {
            TrackRow(
                title = item.track.title,
                subtitle = item.track.artist,
                onClick = {
                    haptics.tap()
                    onPlay()
                },
                artworkUrl = item.track.image,
                onLongClick = onLongClick?.let { { it(item) } },
                trailing = { trailing() },
            )
        }
    }
}

// + on a "Next from" or suggested song: moves it into the user's queue.
@Composable
private fun PromoteButton(item: QueueItem, actions: QueueActions) {
    RowButton(
        icon = R.drawable.ic_playlist_add,
        label = stringResource(R.string.player_queue_promote, item.track.title),
        onClick = { actions.onPromote(item.id) },
    )
}

@Composable
private fun RowButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    IconButton(onClick = {
        haptics.tap()
        onClick()
    }) {
        Icon(painterResource(icon), contentDescription = label, tint = Color.White.copy(alpha = 0.55f))
    }
}

// The handle on an "In your queue" row: press and drag it up or down to move the song.
@Composable
private fun DragHandle(index: Int, reorder: ReorderState) {
    val haptics = rememberHaptics()
    val place by rememberUpdatedState(index)
    Box(
        Modifier
            .size(48.dp)
            .pointerInput(reorder) {
                detectDragGestures(
                    onDragStart = {
                        haptics.thud()
                        reorder.start(place)
                    },
                    onDragEnd = reorder::stop,
                    onDragCancel = reorder::stop,
                    onDrag = { change, amount ->
                        change.consume()
                        reorder.drag(amount.y)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Not read out: TalkBack can't drag, and gets Move up / Move down on the row instead.
        Icon(
            painterResource(R.drawable.ic_drag_indicator),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
        )
    }
}

// Autoplay on or off: similar songs once everything above has played. The whole row is the switch.
@Composable
private fun AutoplaySwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        checked = on,
        onCheckedChange = onChange,
        supportingContent = { Text(stringResource(R.string.player_queue_autoplay_detail)) },
        leadingContent = { Icon(painterResource(R.drawable.ic_all_inclusive), contentDescription = null) },
        trailingContent = {
            Switch(
                checked = on,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
        },
        // On or off, it looks the same: the switch says which.
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            leadingContentColor = Color.White.copy(alpha = 0.7f),
            supportingContentColor = Color.White.copy(alpha = 0.55f),
            selectedContainerColor = Color.Transparent,
            selectedContentColor = Color.White,
            selectedLeadingContentColor = Color.White.copy(alpha = 0.7f),
            selectedSupportingContentColor = Color.White.copy(alpha = 0.55f),
        ),
        // Lined up with the songs' covers and buttons.
        modifier = Modifier.padding(top = Spacing.s4, start = Spacing.s2, end = Spacing.s2),
    ) {
        Text(stringResource(R.string.player_queue_autoplay), style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(heightDp = 900)
@Composable
private fun QueuePreview() {
    PreviewSurface {
        Surface(color = SheetColor, shape = BottomSheetDefaults.ExpandedShape) {
            QueueContent(PlayerSamples.queue, isPlaying = true, findingMore = true, actions = QueueActions())
        }
    }
}
