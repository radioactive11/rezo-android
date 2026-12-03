package com.radioactive11.rezo.ui.artist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.MotionArtwork
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

// The frame the artist and album pages share (the iPhone app's ArtistView and AlbumView): a header
// of art running up under the status bar as the list's first item, the list's other items below
// it, and the top bar over it all. The bar is see-through over the art and turns solid, with the
// page's title, once the art has (nearly) scrolled away.

/**
 * A page whose first item ([content]'s first) is a header [heroHeight] tall under the status bar.
 * [titleBeforeEnd]: how far before the header's end the top bar turns solid.
 */
@Composable
internal fun HeroPage(
    title: String,
    heroHeight: Dp,
    titleBeforeEnd: Dp,
    listState: LazyListState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.(onImage: Boolean) -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
    val solidAfter = with(density) { (heroHeight - titleBeforeEnd).roundToPx() } - statusBar
    val solid by remember(listState, solidAfter) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > solidAfter
        }
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = Spacing.s10),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
        DetailTopBar(title = title, onBack = onBack, solid = solid, actions = actions)
    }
}

/**
 * The header's picture: a moving video over a still (or just the still), lagging behind the
 * scroll at [parallax] times its speed so it seems further away. Put it in a header that clips.
 * [playing] false holds the video still (Now Playing is covering the page).
 */
@Composable
internal fun HeroBackdrop(
    videoUrl: String?,
    imageUrl: String?,
    listState: LazyListState,
    heroHeight: Dp,
    parallax: Float,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val heightPx = with(LocalDensity.current) { heroHeight.toPx() }
    MotionArtwork(
        videoUrl = videoUrl,
        imageUrl = imageUrl,
        contentDescription = null,
        playing = playing,
        placeholderColor = Palette.gray900,
        // Read while drawing, so scrolling only moves the picture instead of redrawing the page.
        modifier = modifier.graphicsLayer {
            val scrolled = if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else heightPx
            translationY = scrolled.coerceIn(0f, heightPx) * parallax
        },
    )
}

// Over the header's picture: a little darker at the top (the status bar and top bar's buttons) and
// fading to black at the foot (the text there, and the page below).
internal val HeroShade = Brush.verticalGradient(
    0f to Palette.black.copy(alpha = 0.4f),
    0.25f to Palette.black.copy(alpha = 0f),
    0.5f to Palette.black.copy(alpha = 0f),
    1f to Palette.black,
)
