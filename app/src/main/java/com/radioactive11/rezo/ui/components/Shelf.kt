package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A sideways row of covers, tiles or portraits that scrolls on its own (Discography, More by,
 * Fans also like, genre tiles). It starts at the screen's text margin, scrolls to the edge, and
 * settles with an item lined up at the margin rather than cut in half ([snap]).
 *
 * Fill it like a LazyRow: `Shelf { items(albums, key = { it.id }) { CoverTile(...) } }`.
 */
@Composable
fun Shelf(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(horizontal = Spacing.screenEdge),
    spacing: Dp = Spacing.shelfGap,
    snap: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val snapping = rememberSnapFlingBehavior(state, SnapPosition.Start)
    LazyRow(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        flingBehavior = if (snap) snapping else ScrollableDefaults.flingBehavior(),
        content = content,
    )
}

@Preview
@Composable
private fun ShelfPreview() {
    PreviewSurface {
        SectionHeader("Discography", onClick = {})
        Shelf {
            items((1..6).toList()) { i ->
                CoverTile("Album $i", "Album · 202$i", "https://example.com/album$i.jpg", onClick = {})
            }
        }
    }
}
