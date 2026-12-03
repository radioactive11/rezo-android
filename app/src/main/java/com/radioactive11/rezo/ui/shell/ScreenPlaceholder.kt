package com.radioactive11.rezo.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A stand-in for a screen that isn't built yet: its name, what it was opened with, and a few
 * sample pages to open, so the frame (tabs, back, pages per tab) can be tried on a phone before the
 * screens exist. Each screen file replaces its use of this with the real thing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreenPlaceholder(
    name: String,
    modifier: Modifier = Modifier,
    parameters: Map<String, Any?> = emptyMap(),
    samplePages: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = Spacing.screenEdge, vertical = Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Text(name, style = MaterialTheme.typography.headlineLarge)
        Text(
            text = stringResource(R.string.shell_placeholder_note),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        parameters.forEach { (key, value) ->
            Text("$key = $value", style = MaterialTheme.typography.bodyMedium)
        }
        // Only inside the app frame, which has a Navigator (not on the login screen).
        if (samplePages) {
            val navigator = LocalNavigator.current
            Text(
                text = stringResource(R.string.shell_placeholder_try),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = Spacing.s6),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                SamplePages.forEach { (label, route) ->
                    OutlinedButton(onClick = { navigator.open(route) }) { Text(label) }
                }
            }
        }
    }
}

// Pages with made-up ids, only for trying the frame. The labels are code names, not app text.
private val SamplePages = listOf(
    "Artist" to Route.Artist("sample-artist", "Okomi"),
    "Discography" to Route.Discography("sample-artist", "Okomi"),
    "Album" to Route.Album("sample-album", "Saltwater Letters"),
    "Playlist" to Route.Playlist("sample-playlist", "Late nights"),
    "Genre" to Route.Genre("18", "Hip-Hop/Rap"),
    "All genres" to Route.AllGenres,
)

@Preview
@Composable
private fun ScreenPlaceholderPreview() {
    PreviewSurface {
        CompositionLocalProvider(LocalNavigator provides Navigator()) {
            ScreenPlaceholder("AlbumScreen", parameters = mapOf("id" to "123", "title" to null))
        }
    }
}
