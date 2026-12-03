package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.remember
import com.radioactive11.rezo.ui.shell.AppShell
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.shell.Route
import com.radioactive11.rezo.ui.shell.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The app frame: navigation bar, mini player slot, a page, Now Playing.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShellScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun home() = screenshots.captureScreen("shell_home") {
        AppShell()
    }

    @Test
    fun libraryWithAPageOpen() = screenshots.captureScreen("shell_library_album") {
        val navigator = remember {
            Navigator().apply {
                select(Tab.Library)
                open(Route.Album("1", "Saltwater Letters"))
            }
        }
        AppShell(navigator = navigator)
    }

    @Test
    fun nowPlayingOpen() = screenshots.captureScreen("shell_now_playing") {
        AppShell(navigator = remember { Navigator().apply { openNowPlaying() } })
    }
}
