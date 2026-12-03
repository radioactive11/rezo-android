package com.radioactive11.rezo.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing

// The shapes covers come in: square (full-bleed covers), rounded (most covers) and circle (artists).
object ArtworkShape {
    val Square: Shape = RectangleShape
    val Rounded: Shape = RoundedCornerShape(Radius.md)
    val Circle: Shape = CircleShape

    fun rounded(radius: Dp): Shape = RoundedCornerShape(radius)
}

/**
 * A cover or portrait from the web. It fills whatever size it's given (cropping the edges if the
 * shapes differ), so always give it one: `Modifier.size(48.dp)` or
 * `Modifier.fillMaxWidth().aspectRatio(1f)`. It never changes the size of the layout around it.
 *
 * - [url]: the server's image link, as it comes from the API. The right size is asked for
 *   automatically from how big the image is drawn (see [ArtworkUrl]); pass [pixels] to override.
 * - While it loads, or when there's no image, it shows [placeholderColor], plus [fallbackIcon] if
 *   given (a music note for an empty playlist, a person for an artist without a photo).
 * - [contentDescription]: null when the image is decoration next to text that already says what it
 *   is (a row's cover next to the song's title).
 */
@Composable
fun Artwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = ArtworkShape.Rounded,
    pixels: Int? = null,
    @DrawableRes fallbackIcon: Int? = null,
    placeholderColor: Color = Palette.artworkPlaceholder,
) {
    BoxWithConstraints(
        modifier = modifier.clip(shape).background(placeholderColor),
        contentAlignment = Alignment.Center,
    ) {
        val size = pixels ?: ArtworkUrl.pixelsFor(constraints.largestSide())
        val link = remember(url, size) { ArtworkUrl.at(url, size) }
        var failed by remember(link) { mutableStateOf(false) }

        if ((link == null || failed) && fallbackIcon != null) {
            Icon(
                painter = painterResource(fallbackIcon),
                contentDescription = null,
                tint = Palette.gray500,
                modifier = Modifier.fillMaxSize(0.4f),
            )
        }
        if (link != null) {
            val context = LocalContext.current
            val request = remember(link, context) {
                ImageRequest.Builder(context).data(link).crossfade(Motion.BASE).build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

// The size the image is drawn at, in pixels. A cover with no size of its own (only possible by
// mistake) asks for a medium image rather than nothing.
private fun Constraints.largestSide(): Int {
    val width = if (hasBoundedWidth) maxWidth else 0
    val height = if (hasBoundedHeight) maxHeight else 0
    return maxOf(width, height).takeIf { it > 0 } ?: 600
}

@Preview
@Composable
private fun ArtworkPreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s5)) {
            Artwork("https://example.com/a.jpg", null, Modifier.size(72.dp), shape = ArtworkShape.Square)
            Artwork("https://example.com/b.jpg", null, Modifier.size(72.dp))
            Artwork("https://example.com/c.jpg", null, Modifier.size(72.dp), shape = ArtworkShape.Circle)
            Artwork(null, null, Modifier.size(72.dp), fallbackIcon = R.drawable.ic_music_note)
        }
    }
}
