package com.radioactive11.rezo.ui.library

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.PlaylistSong
import com.radioactive11.rezo.data.model.Track
import com.radioactive11.rezo.ui.components.Artwork
import com.radioactive11.rezo.ui.components.ArtworkUrl
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.channels.Channel

// The pieces a playlist's page is made of (handoff 25b).

// MARK: - Header

/**
 * The first song's cover, blurred, brighter in colour and darkened, fading to black: the glow
 * behind the header. Android 12 and newer blur it; older phones get a tiny copy stretched big,
 * which looks nearly the same.
 */
@Composable
fun PlaylistBackdrop(cover: String?, modifier: Modifier = Modifier) {
    if (cover == null) return
    val context = LocalContext.current
    val blurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val link = remember(cover, blurs) { ArtworkUrl.at(cover, if (blurs) 300 else 50) }
    val request = remember(link, context) { ImageRequest.Builder(context).data(link).build() }
    // saturate(1.5) brightness(.45)
    val filter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(1.5f)
                timesAssign(ColorMatrix(floatArrayOf(0.45f, 0f, 0f, 0f, 0f, 0f, 0.45f, 0f, 0f, 0f, 0f, 0f, 0.45f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            },
        )
    }
    Box(modifier.clip(RoundedCornerShape(0.dp))) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = filter,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { scaleX = 1.4f; scaleY = 1.4f }
                .then(if (blurs) Modifier.blur(60.dp) else Modifier),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Palette.black)),
        )
    }
}

/**
 * Play (from the top of the view; Pause while this playlist plays) and Shuffle, orange while
 * shuffle is on for this playlist. The shared PlayShuffleButtons, plus the shuffle state the
 * playlist handoff asks for.
 */
@Composable
fun PlaylistPlayButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    enabled: Boolean,
    playLabel: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge).alpha(if (enabled) 1f else 0.4f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onPlay,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .weight(1f)
                .height(Sizes.actionButtonHeight)
                .semantics { contentDescription = playLabel },
        ) {
            Icon(
                painterResource(if (isPlaying) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                null,
                Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                stringResource(if (isPlaying) R.string.components_pause else R.string.components_play),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        val shuffleColour = if (shuffleOn) MaterialTheme.colorScheme.primary else Color.White
        FilledTonalButton(
            onClick = onShuffle,
            enabled = enabled,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Palette.surfaceActive,
                contentColor = shuffleColour,
                disabledContainerColor = Palette.surfaceActive,
                disabledContentColor = shuffleColour,
            ),
            modifier = Modifier.weight(1f).height(Sizes.actionButtonHeight),
        ) {
            Icon(painterResource(R.drawable.ic_shuffle), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.components_shuffle), style = MaterialTheme.typography.labelLarge)
        }
    }
}

// MARK: - Search and sort

// The field and buttons on the search row: white 10% fill, rounded 12.
private val ToolShape = RoundedCornerShape(Radius.lg)

/** Search in playlist (filters titles and artists as you type) and the sort menu. */
@Composable
fun PlaylistTools(
    query: String,
    onQuery: (String) -> Unit,
    sort: PlaylistSort,
    sorts: List<PlaylistSort>,
    defaultSort: PlaylistSort,
    onSort: (PlaylistSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompactSearchField(
            value = query,
            onValueChange = onQuery,
            placeholder = stringResource(R.string.playlist_search),
            modifier = Modifier.weight(1f),
        )
        SortMenu(sort, sorts, defaultSort, onSort)
    }
}

// A search field 48dp tall (Material's full-size field is 56): magnifier, text, and ✕ to clear.
@Composable
fun CompactSearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    // The field keeps its own text (and cursor); [value] and [onValueChange] keep the owner in step.
    val field = rememberTextFieldState(value)
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (field.text.toString() != value) field.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { text -> if (text != latestValue) latestChange(text) }
    }
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.heightIn(min = Sizes.touchTarget).background(Palette.surfaceActive, ToolShape),
        decorator = { field ->
            Row(Modifier.padding(start = Spacing.s5), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_search), null, tint = Palette.gray400, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(horizontal = Spacing.s4), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = textStyle, color = Palette.gray400, maxLines = 1)
                    field()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(painterResource(R.drawable.ic_cancel_filled), stringResource(R.string.playlist_clear_search), tint = Palette.gray400)
                    }
                } else {
                    Spacer(Modifier.width(Spacing.s4))
                }
            }
        },
    )
}

// "Sort" (white) in the playlist's own order, else the sort's name in orange; a menu of the sorts
// with a tick on the current one.
@Composable
private fun SortMenu(sort: PlaylistSort, sorts: List<PlaylistSort>, defaultSort: PlaylistSort, onSort: (PlaylistSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val custom = sort == defaultSort
    val colour = if (custom) Color.White else MaterialTheme.colorScheme.primary
    val spoken = stringResource(R.string.playlist_sort_spoken, stringResource(sort.label))
    Box {
        FilledTonalButton(
            onClick = { open = true },
            shape = ToolShape,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Palette.surfaceActive, contentColor = colour),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier.height(Sizes.touchTarget).semantics { contentDescription = spoken },
        ) {
            Icon(painterResource(R.drawable.ic_swap_vert), null, Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.s3))
            Text(
                text = if (custom) stringResource(R.string.playlist_sort) else stringResource(sort.label),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.width(220.dp)) {
            sorts.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    trailingIcon = if (option == sort) {
                        { Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        haptics.select()
                        open = false
                        onSort(option)
                    },
                )
            }
        }
    }
}

// MARK: - Songs

/**
 * A song: its cover (with moving bars while it plays), the title over the artist and when it was
 * added, the face of whoever added it (shared playlists, as in the handoff's 25c), a heart if
 * you've liked it (tap to unlike) and ⋮ for its options. Tapping the row plays it.
 */
@Composable
fun PlaylistSongRow(
    song: PlaylistSong,
    subtitle: String,
    adder: PlaylistPerson?,
    adderName: String?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    liked: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    onUnlike: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val addedBy = adderName?.let { stringResource(R.string.playlist_added_by, it) }
    TrackRow(
        title = song.name,
        subtitle = subtitle,
        onClick = onPlay,
        artworkUrl = song.image,
        isCurrent = isCurrent,
        isPlaying = isPlaying,
        showDivider = divider,
        onLongClick = onLongClick,
        modifier = modifier,
        trailing = {
            if (adder != null && addedBy != null) {
                Face(
                    person = adder,
                    size = 22.dp,
                    modifier = Modifier.padding(end = Spacing.s2).clearAndSetSemantics { contentDescription = addedBy },
                )
            }
            if (liked) {
                IconButton(onClick = onUnlike) {
                    Icon(
                        painterResource(R.drawable.ic_favorite_filled),
                        stringResource(R.string.playlist_unlike),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            MoreButton(onClick = onMore, contentDescription = stringResource(R.string.playlist_song_options, song.name))
        },
    )
}

// A song in edit mode: the red ⊖ takes it out at once (with Undo); ≡ drags it (when it can move).
@Composable
fun EditSongRow(
    song: PlaylistSong,
    onRemove: () -> Unit,
    dragHandle: Modifier?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val up = stringResource(R.string.playlist_move_up)
    val down = stringResource(R.string.playlist_move_down)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics {
                customActions = listOfNotNull(
                    onMoveUp?.let { move -> CustomAccessibilityAction(up) { move(); true } },
                    onMoveDown?.let { move -> CustomAccessibilityAction(down) { move(); true } },
                )
            }
            .padding(start = Spacing.s2, end = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val removeLabel = stringResource(R.string.playlist_remove_song, song.name)
        IconButton(onClick = onRemove, modifier = Modifier.semantics { contentDescription = removeLabel }) {
            RemoveBadge()
        }
        Artwork(song.image, null, Modifier.size(Sizes.rowArtwork))
        Column(Modifier.weight(1f).padding(horizontal = Spacing.s5)) {
            Text(
                song.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artistName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (dragHandle != null) {
            Box(dragHandle.size(Sizes.touchTarget), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_drag_handle),
                    stringResource(R.string.playlist_reorder_song, song.name),
                    tint = Palette.gray400,
                )
            }
        }
    }
}

/**
 * The edit panel (yours only): name, description and the invite link switch (on: anyone with the
 * link can join and add songs; off: nobody new can join, and the people in it stay). The server
 * has no public playlists, so there's no Public switch.
 */
@Composable
fun PlaylistEditPanel(draft: PlaylistDraft, onDraft: (PlaylistDraft) -> Unit, modifier: Modifier = Modifier) {
    // White 8% fields, without Material's underline.
    val fieldColours = TextFieldDefaults.colors(
        focusedContainerColor = Color.White.copy(alpha = 0.08f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )
    val shape = RoundedCornerShape(Radius.lg)
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.s6), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextField(
            value = draft.title,
            onValueChange = { onDraft(draft.copy(title = it.take(100))) },
            label = { Text(stringResource(R.string.library_playlist_name)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge,
            shape = shape,
            colors = fieldColours,
            modifier = Modifier.fillMaxWidth(),
        )
        TextField(
            value = draft.description,
            onValueChange = { onDraft(draft.copy(description = it.take(300))) },
            label = { Text(stringResource(R.string.playlist_description)) },
            placeholder = { Text(stringResource(R.string.playlist_description_hint)) },
            minLines = 3,
            maxLines = 5,
            shape = shape,
            colors = fieldColours,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.08f), shape)
                .padding(start = Spacing.s6, end = Spacing.s5, top = Spacing.s5, bottom = Spacing.s5),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.playlist_invite_link_switch), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.playlist_invite_link_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = draft.inviteLink,
                onCheckedChange = { onDraft(draft.copy(inviteLink = it)) },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
        }
    }
}

// "Drag ≡ to reorder. Tap ⊖ to remove.", with the real icons in the sentence.
@Composable
fun EditHint(canReorder: Boolean, modifier: Modifier = Modifier) {
    val handle = "handle"
    val minus = "minus"
    val template = if (canReorder) {
        stringResource(R.string.playlist_edit_hint, "\u0000", "\u0001")
    } else {
        stringResource(R.string.playlist_edit_hint_remove_only, "\u0001")
    }
    val text = buildAnnotatedString {
        template.forEach { char ->
            when (char) {
                '\u0000' -> appendInlineContent(handle, "≡")
                '\u0001' -> appendInlineContent(minus, "⊖")
                else -> append(char)
            }
        }
    }
    val icon = Placeholder(1.3.em, 1.3.em, PlaceholderVerticalAlign.TextCenter)
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        inlineContent = mapOf(
            handle to InlineTextContent(icon) { Icon(painterResource(R.drawable.ic_drag_handle), null, tint = Palette.gray400) },
            minus to InlineTextContent(icon) { RemoveBadge(size = 16.dp) },
        ),
        modifier = modifier.padding(horizontal = Spacing.screenEdge),
    )
}

// A suggested song with ⊕ to add it to the end of the playlist. Tapping the row plays it;
// [onLongClick] opens the song's menu.
@Composable
fun SuggestionRow(
    track: Track,
    playlistName: String,
    canAdd: Boolean,
    onAdd: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    TrackRow(
        title = track.title,
        subtitle = track.artist,
        onClick = onPlay,
        artworkUrl = track.image,
        onLongClick = onLongClick,
        modifier = modifier,
        trailing = if (canAdd) {
            {
                IconButton(onClick = {
                    haptics.tap()
                    onAdd()
                }) {
                    Icon(
                        painterResource(R.drawable.ic_add_circle),
                        stringResource(R.string.playlist_add_song_to, track.title, playlistName),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}

// A hairline between rows that don't draw their own.
@Composable
fun RowDivider(modifier: Modifier = Modifier, start: Dp = Spacing.screenEdge) {
    HorizontalDivider(modifier.padding(start = start), thickness = 0.5.dp)
}

// MARK: - Dragging to reorder

/**
 * Drag-to-reorder for a LazyColumn whose song rows have keys made by [songKey]: the row under the
 * finger lifts and follows it, and the others slide out of its way. [onMove] swaps two songs (by
 * their keys) as it passes them; [onEnd] runs when it's let go. Near the top or bottom the list
 * scrolls along.
 */
@Stable
class ReorderState internal constructor(
    private val list: LazyListState,
    private val onMove: (from: Any, to: Any) -> Unit,
    private val onEnd: (key: Any) -> Unit,
    private val isSong: (key: Any) -> Boolean,
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    private var dragged by mutableFloatStateOf(0f)
    private var startOffset by mutableIntStateOf(0)
    internal val scroll = Channel<Float>(Channel.CONFLATED)

    private val draggingInfo: LazyListItemInfo?
        get() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey }

    // How far the lifted row sits from where the list would put it.
    val offset: Float
        get() = draggingInfo?.let { startOffset + dragged - it.offset } ?: 0f

    fun start(key: Any) {
        val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        draggingKey = key
        startOffset = info.offset
        dragged = 0f
    }

    fun drag(by: Float) {
        dragged += by
        val item = draggingInfo ?: return
        val top = item.offset + offset
        val middle = top + item.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != item.key && isSong(it.key) && middle.toInt() in it.offset..(it.offset + it.size)
        }
        if (target != null) {
            // The list keeps its first row in place by key; swapping that row would scroll the
            // list with it, so it's told to stay where it is.
            if (item.index == list.firstVisibleItemIndex || target.index == list.firstVisibleItemIndex) {
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            }
            onMove(item.key, target.key)
        } else {
            val viewTop = list.layoutInfo.viewportStartOffset
            val viewBottom = list.layoutInfo.viewportEndOffset
            val edge = item.size / 2f
            when {
                top < viewTop + edge -> scroll.trySend(-(viewTop + edge - top).coerceAtMost(40f))
                top + item.size > viewBottom - edge -> scroll.trySend((top + item.size - viewBottom + edge).coerceAtMost(40f))
            }
        }
    }

    fun end() {
        val key = draggingKey ?: return
        draggingKey = null
        dragged = 0f
        onEnd(key)
    }
}

@Composable
fun rememberReorderState(
    list: LazyListState,
    onMove: (from: Any, to: Any) -> Unit,
    onEnd: (key: Any) -> Unit,
    isSong: (key: Any) -> Boolean,
): ReorderState {
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val state = remember(list) { ReorderState(list, { a, b -> move(a, b) }, { end(it) }, isSong) }
    LaunchedEffect(state) {
        for (by in state.scroll) list.scrollBy(by)
    }
    return state
}

// The ≡ handle's touch: dragging it moves its row.
fun Modifier.dragHandle(state: ReorderState, key: Any, onStart: () -> Unit): Modifier = pointerInput(state, key) {
    detectDragGestures(
        onDragStart = {
            onStart()
            state.start(key)
        },
        onDrag = { change, amount ->
            change.consume()
            state.drag(amount.y)
        },
        onDragEnd = { state.end() },
        onDragCancel = { state.end() },
    )
}

// The lifted row: on top of the others, following the finger, on a raised grey.
fun Modifier.reorderLift(state: ReorderState, key: Any): Modifier =
    if (state.draggingKey == key) {
        zIndex(1f)
            .graphicsLayer { translationY = state.offset }
            .shadow(12.dp, RoundedCornerShape(0.dp))
            .background(Palette.gray850)
    } else {
        this
    }

// How the other rows slide out of the way (none when animations are off).
internal val RowShift = Motion.rezo<androidx.compose.ui.unit.IntOffset>(220)
