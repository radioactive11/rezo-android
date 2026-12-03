package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.github.takahirom.roborazzi.DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.radioactive11.rezo.data.library.LibraryFilter
import com.radioactive11.rezo.data.library.LibraryPhase
import com.radioactive11.rezo.data.library.LibrarySort
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.library.InviteSheet
import com.radioactive11.rezo.ui.library.LibraryContent
import com.radioactive11.rezo.ui.library.LibraryLayout
import com.radioactive11.rezo.ui.library.LibrarySamples
import com.radioactive11.rezo.ui.library.LibraryUiState
import com.radioactive11.rezo.ui.library.NewPlaylistSheet
import com.radioactive11.rezo.ui.library.SortSheet
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.theme.RezoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The Library tab: the grid, the list, empty, loading, failed, and each of its sheets.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val loaded = LibraryUiState(phase = LibraryPhase.LOADED, items = LibrarySamples.items)

    @Test
    fun grid() = screenshots.captureScreen("library_grid") { Library(loaded) }

    @Test
    fun list() = screenshots.captureScreen("library_list") { Library(loaded.copy(layout = LibraryLayout.LIST)) }

    @Test
    fun filtered() = screenshots.captureScreen("library_filtered") {
        Library(loaded.copy(filter = LibraryFilter.SHARED, sort = LibrarySort.ALPHABETICAL, items = LibrarySamples.items.filter { it.isShared }))
    }

    @Test
    fun empty() = screenshots.captureScreen("library_empty") { Library(loaded.copy(items = emptyList())) }

    @Test
    fun emptyFilter() = screenshots.captureScreen("library_empty_filter") {
        Library(loaded.copy(items = emptyList(), filter = LibraryFilter.ARTISTS))
    }

    @Test
    fun loading() = screenshots.captureScreen("library_loading") { Library(LibraryUiState()) }

    @Test
    fun failed() = screenshots.captureScreen("library_failed") { Library(LibraryUiState(phase = LibraryPhase.FAILED)) }

    @Test
    fun newPlaylist() = screenshots.captureWithSheets("library_sheet_new") {
        Library(loaded)
        NewPlaylistSheet(onDismiss = {}, onCreate = { _, _ -> }, creating = false)
    }

    @Test
    fun sort() = screenshots.captureWithSheets("library_sheet_sort") {
        Library(loaded)
        SortSheet(sort = LibrarySort.RECENTS, onSort = {}, onDismiss = {})
    }

    @Test
    fun invite() = screenshots.captureWithSheets("library_sheet_invite") {
        Library(loaded)
        InviteSheet(
            playlist = LibrarySamples.lateNights,
            people = listOf(LibrarySamples.you, LibrarySamples.priya, LibrarySamples.jonah),
            busy = false,
            onDismiss = {},
            onCopy = {},
            onShare = {},
            onRemove = {},
            onReset = {},
            onTurnOff = {},
        )
    }

    // A playlist whose link is off, opened by someone who isn't its owner.
    @Test
    fun inviteAsMember() = screenshots.captureWithSheets("library_sheet_invite_member") {
        Library(loaded)
        InviteSheet(
            playlist = LibrarySamples.sundayReset,
            people = listOf(LibrarySamples.priya, LibrarySamples.you, LibrarySamples.sam),
            busy = false,
            onDismiss = {},
            onCopy = {},
            onShare = {},
            onRemove = {},
            onReset = {},
            onTurnOff = {},
        )
    }
}

@Composable
private fun Library(state: LibraryUiState) {
    LibraryContent(
        state = state,
        onFilter = {},
        onOpenSort = {},
        onToggleLayout = {},
        onNewPlaylist = {},
        onOpen = {},
        onRefresh = {},
    )
}

/**
 * Like [ScreenshotRule.captureScreen], but takes the whole screen, so bottom sheets and dialogs
 * (which Android draws in windows of their own) are in the picture too.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ScreenshotRule.captureWithSheets(name: String, settleMillis: Long = 1_500, content: @Composable () -> Unit) {
    compose.mainClock.autoAdvance = false
    compose.setContent { SheetFrame(content) }
    compose.mainClock.advanceTimeBy(settleMillis)
    compose.waitForIdle()
    captureScreenRoboImage("$DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH/$name.png")
}

// The same frame ScreenshotRule draws in: preview mode, Rezo's theme, a Navigator and a Toaster.
@Composable
private fun SheetFrame(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        RezoTheme {
            PreviewArtwork {
                val navigator = remember { Navigator() }
                val toaster = remember { Toaster() }
                CompositionLocalProvider(LocalNavigator provides navigator, LocalToaster provides toaster) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        content()
                    }
                }
            }
        }
    }
}
