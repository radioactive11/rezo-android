package com.radioactive11.rezo.ui.player

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Dragging rows of a LazyColumn into a new order, by a handle (the queue's "In your queue"). Only
 * the rows in [movable] (their places in the list) can move, and only among themselves. As the
 * dragged row's middle passes another row, [onMove] is called with their positions within
 * [movable], so the list underneath changes as you drag and the other rows slide out of the way.
 *
 * The row being dragged is known by its place in the list, not its key: just after a move, the list
 * still has its old layout for a moment, and going by place keeps the row from swapping straight
 * back.
 */
@Stable
internal class ReorderState(private val list: LazyListState, private val scope: CoroutineScope) {
    var movable: IntRange = IntRange.EMPTY
    var onMove: (from: Int, to: Int) -> Unit = { _, _ -> }

    // The place of the row being dragged, while one is.
    var draggingIndex by mutableStateOf<Int?>(null)
        private set

    // Where the dragged row was when the finger went down, and how far it's moved since.
    private var startOffset = 0
    private var dragged by mutableFloatStateOf(0f)

    private val draggingItem: LazyListItemInfo?
        get() = draggingIndex?.let { index -> list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } }

    // How far to draw the dragged row from where the list puts it, so it stays under the finger.
    val draggingOffset: Float
        get() = draggingItem?.let { startOffset + dragged - it.offset } ?: 0f

    fun start(index: Int) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
        draggingIndex = index
        startOffset = item.offset
        dragged = 0f
    }

    fun drag(by: Float) {
        dragged += by
        val current = draggingItem ?: return
        val middle = current.offset + draggingOffset + current.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            item.index in movable && item.index != current.index && middle.toInt() in item.offset..(item.offset + item.size)
        }
        if (target != null) {
            onMove(current.index - movable.first, target.index - movable.first)
            draggingIndex = target.index
            return
        }
        // Near the top or bottom of the list: scroll, so rows further away can be reached.
        val edge = current.size / 2f
        val top = current.offset + draggingOffset
        val bottom = top + current.size
        val scrollBy = when {
            top < list.layoutInfo.viewportStartOffset + edge -> -edge / 4
            bottom > list.layoutInfo.viewportEndOffset - edge -> edge / 4
            else -> 0f
        }
        if (scrollBy != 0f) scope.launch { list.scrollBy(scrollBy) }
    }

    fun stop() {
        draggingIndex = null
        dragged = 0f
    }
}

@Composable
internal fun rememberReorderState(list: LazyListState): ReorderState {
    val scope = rememberCoroutineScope()
    return remember(list) { ReorderState(list, scope) }
}
