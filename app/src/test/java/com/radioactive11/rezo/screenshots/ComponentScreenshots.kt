package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.AccountButton
import com.radioactive11.rezo.ui.components.ArtistTile
import com.radioactive11.rezo.ui.components.CoverTile
import com.radioactive11.rezo.ui.components.DetailTopBar
import com.radioactive11.rezo.ui.components.DurationText
import com.radioactive11.rezo.ui.components.EmptyState
import com.radioactive11.rezo.ui.components.ErrorState
import com.radioactive11.rezo.ui.components.GenreTile
import com.radioactive11.rezo.ui.components.LoadingState
import com.radioactive11.rezo.ui.components.MoreButton
import com.radioactive11.rezo.ui.components.PlayShuffleButtons
import com.radioactive11.rezo.ui.components.PlayingIndicator
import com.radioactive11.rezo.ui.components.RezoFilterChip
import com.radioactive11.rezo.ui.components.SectionHeader
import com.radioactive11.rezo.ui.components.Shelf
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.components.TrackListSkeleton
import com.radioactive11.rezo.ui.components.TrackRow
import com.radioactive11.rezo.ui.components.formatCount
import com.radioactive11.rezo.ui.components.formatDuration
import com.radioactive11.rezo.ui.shell.AppShell
import com.radioactive11.rezo.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// Every shared piece in ui/components, on a few phone-sized sheets, to check how they look.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComponentScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun rows() = screenshots.captureScreen("components_rows") {
        Sheet {
            SectionHeader("Trending")
            TrackRow(
                "Glass Hours", "Nova Reyes · ${formatCount(2_100_000)}", {},
                artworkUrl = "https://example.com/1.jpg", number = 4, showDivider = true,
                trailing = { MoreButton({}) },
            )
            TrackRow(
                "Saltwater Letters", "Okomi · ${formatCount(980_000)}", {},
                artworkUrl = "https://example.com/2.jpg", number = 5, isCurrent = true, isPlaying = true,
                showDivider = true, trailing = { MoreButton({}) },
            )
            TrackRow("Paper Moons", "Okomi", {}, artworkUrl = "https://example.com/3.jpg", trailing = { MoreButton({}) })
            SectionHeader("Saltwater Letters (album rows)", onClick = {})
            TrackRow(
                "Low Tide", null, {}, showArtwork = false, number = 1,
                trailing = { DurationText(formatDuration(208_000)); MoreButton({}) },
            )
            TrackRow(
                "Harbour Lights", null, {}, showArtwork = false, number = 2, isCurrent = true, isPlaying = true,
                trailing = { DurationText(formatDuration(3_725_000)); MoreButton({}) },
            )
            TrackRow("Can't play this one", "Unavailable", {}, artworkUrl = null, enabled = false)
            SectionHeader("Loading")
            TrackListSkeleton(rows = 3, showNumber = true)
        }
    }

    @Test
    fun tiles() = screenshots.captureScreen("components_tiles") {
        Sheet {
            DetailTopBar(title = "Saltwater Letters", onBack = {}, actions = { MoreButton({}, onImage = it) })
            Box(Modifier.fillMaxWidth().height(80.dp).background(Color(0xFFD9A066))) {
                DetailTopBar(title = "Over a cover", onBack = {}, solid = false, actions = { MoreButton({}, onImage = it) })
            }
            SectionHeader("Your artists", actionLabel = "See all", onClick = {})
            Shelf(spacing = Spacing.s6) {
                item { ArtistTile("Okomi", "https://example.com/a1.jpg", {}, size = 76.dp, selected = true, hasNewRelease = true) }
                item { ArtistTile("Nova Reyes", "https://example.com/a2.jpg", {}, size = 76.dp, hasNewRelease = true) }
                item { ArtistTile("Harbour", "https://example.com/a3.jpg", {}, size = 76.dp) }
                item { ArtistTile("No photo yet", null, {}, size = 76.dp) }
            }
            Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                RezoFilterChip("All", selected = true, onClick = {})
                RezoFilterChip("Pop", selected = false, onClick = {})
                RezoFilterChip("Hip-hop", selected = false, onClick = {})
                RezoFilterChip("Okomi", selected = false, onClick = {}, leadingIcon = R.drawable.ic_close)
            }
            SectionHeader("Discography", onClick = {})
            Shelf {
                items(listOf("Saltwater Letters" to "Album · 2025", "Low Tide" to "Single · 2024", "Paper Moons" to "EP · 2023")) { (title, sub) ->
                    CoverTile(title, sub, "https://example.com/$title.jpg", {}, isCurrent = title == "Low Tide", isPlaying = true)
                }
            }
            SectionHeader("Genres")
            Shelf(spacing = Spacing.s5) {
                item { GenreTile("Hip-Hop/Rap", "18", "https://example.com/g1.jpg", {}) }
                item { GenreTile("Punjabi", "punjabi", "https://example.com/g2.jpg", {}) }
                item { GenreTile("Singer/Songwriter", "1267", "https://example.com/g3.jpg", {}) }
            }
            Row(
                Modifier.padding(horizontal = Spacing.screenEdge),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
            ) {
                AccountButton(name = "Sam Rivera", email = "sam@example.com", photoUrl = null, onLogOut = {})
                AccountButton(name = null, email = "nova@example.com", photoUrl = "https://example.com/me.jpg", onLogOut = {})
                PlayingIndicator(isPlaying = false, modifier = Modifier.padding(top = 14.dp).size(20.dp))
            }
        }
    }

    @Test
    fun states() = screenshots.captureScreen("components_states") {
        Sheet {
            PlayShuffleButtons(onPlay = {}, onShuffle = {})
            PlayShuffleButtons(onPlay = {}, onShuffle = {}, isPlaying = true)
            PlayShuffleButtons(onPlay = {}, onShuffle = {}, enabled = false)
            LoadingState()
            EmptyState(
                title = "No albums in Jazz yet",
                message = "This chart refreshes every 6 hours. Check back soon, or explore other genres.",
                icon = R.drawable.ic_album,
                actionLabel = "Back to Explore",
                onAction = {},
            )
            ErrorState(onRetry = {})
        }
    }

    // A notice from the Toaster, as the app frame shows it above the mini player.
    @Test
    fun toast() = screenshots.captureScreen("components_toast") {
        val toaster = remember { Toaster() }
        LaunchedEffect(Unit) { toaster.show("Removed “Low Tide”", durationMillis = 60_000, undo = {}) }
        AppShell(toaster = toaster)
    }

    // A "working on it" notice: a spinner instead of Undo (song radio while it's being found).
    @Test
    fun busyToast() = screenshots.captureScreen("components_toast_busy") {
        val toaster = remember { Toaster() }
        LaunchedEffect(Unit) { toaster.show("Starting song radio…", durationMillis = 60_000, busy = true) }
        AppShell(toaster = toaster)
    }
}

@Composable
private fun Sheet(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(vertical = Spacing.s6),
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) { content() }
}
