package com.radioactive11.rezo.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.ui.theme.Motion

/**
 * The top bar of a page opened from a tab (album, artist, playlist, genre, discography, all genres):
 * a back arrow, the page's title, and [actions] on the right (usually a [MoreButton]).
 *
 * Pages that start with art under the status bar (album, artist, playlist, genre) pass
 * `solid = false` until the art has scrolled away: the bar is then see-through with no title, and
 * its buttons sit on dark circles so they show up on any cover. Once solid, the bar turns black and
 * the title fades in (the iPhone app's scroll-edge effect and inline title).
 *
 * Put it over the page's content in a Box (not in a Scaffold's topBar) when the art goes under it.
 * It pads itself below the status bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = true,
    actions: @Composable RowScope.(onImage: Boolean) -> Unit = {},
) {
    val background by animateColorAsState(
        targetValue = if (solid) MaterialTheme.colorScheme.background else Color.Transparent,
        animationSpec = Motion.rezo(Motion.BASE),
        label = "bar background",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (solid) 1f else 0f,
        animationSpec = Motion.rezo(Motion.BASE),
        label = "bar title",
    )
    Box(modifier.fillMaxWidth()) {
        // A soft shade under the see-through bar, so the status bar's clock and battery stay readable
        // over a bright cover.
        if (!solid) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent))),
            )
        }
        TopAppBar(
            title = {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alpha(titleAlpha),
                )
            },
            navigationIcon = { BackButton(onClick = onBack, onImage = !solid) },
            actions = { actions(!solid) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = background,
                scrolledContainerColor = background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}

@Preview
@Composable
private fun DetailTopBarPreview() {
    PreviewSurface {
        DetailTopBar(title = "Saltwater Letters", onBack = {}, actions = { onImage -> MoreButton({}, onImage = onImage) })
        Box(Modifier.fillMaxWidth().height(120.dp).background(Color(0xFF6A5ACD))) {
            DetailTopBar(title = "Saltwater Letters", onBack = {}, solid = false, actions = { onImage -> MoreButton({}, onImage = onImage) })
        }
    }
}
