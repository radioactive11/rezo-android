package com.radioactive11.rezo.ui.components

import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.radioactive11.rezo.ui.theme.RezoTheme
import com.radioactive11.rezo.ui.theme.Spacing

// Helpers for Android Studio previews and screenshot tests, which have no network: covers are drawn
// as soft two-colour gradients picked from the link, so each sample cover looks different and the
// same link always looks the same.

// Gives every Artwork inside it a made-up cover. Coil only uses this in previews (and in screenshot
// tests, which run as previews).
@OptIn(ExperimentalCoilApi::class)
@Composable
fun PreviewArtwork(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides PreviewCovers, content = content)
}

@OptIn(ExperimentalCoilApi::class)
private val PreviewCovers = AsyncImagePreviewHandler { request ->
    val seed = request.data.toString().hashCode()
    val hue = ((seed ushr 1) % 360).toFloat()
    val top = Color.hsv(hue, 0.55f, 0.85f)
    val bottom = Color.hsv((hue + 40f) % 360f, 0.75f, 0.35f)
    GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(top.toArgb(), bottom.toArgb()),
    ).apply { setSize(600, 600) }.asImage()
}

// A dark page with Rezo's theme and made-up covers, for a component's @Preview.
@Composable
fun PreviewSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    RezoTheme {
        PreviewArtwork {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = modifier.padding(vertical = Spacing.s6),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s5),
                    content = content,
                )
            }
        }
    }
}
