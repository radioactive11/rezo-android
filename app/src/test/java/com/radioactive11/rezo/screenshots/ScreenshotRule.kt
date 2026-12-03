package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH
import com.github.takahirom.roborazzi.captureRoboImage
import com.radioactive11.rezo.testing.composeRule
import com.radioactive11.rezo.testing.withTestActivity
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.shell.LocalNavigator
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.theme.RezoTheme
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Saves what a composable draws as a PNG, the way a phone would draw it (Pixel 7 size, Rezo's dark
 * theme, the Geist font, real icons), without a phone. Use it in a test in app/src/test:
 *
 * ```
 * @RunWith(RobolectricTestRunner::class)
 * @GraphicsMode(GraphicsMode.Mode.NATIVE)
 * class AlbumScreenshots {
 *     @get:Rule val screenshots = ScreenshotRule()
 *
 *     @Test fun loaded() = screenshots.captureScreen("album_loaded") { AlbumContent(sampleAlbum, …) }
 * }
 * ```
 *
 * then run `./gradlew :app:recordRoborazziDebug` and open app/build/outputs/roborazzi/album_loaded.png.
 * One capture per test.
 *
 * Covers are made-up gradients (there's no network), LocalNavigator and LocalToaster work as in the
 * app, and the clock is stopped and moved on by hand, so endless animations (spinners, shimmering
 * placeholders, the playing bars) don't stop the picture from being taken.
 */
class ScreenshotRule : TestRule {
    // The Compose test rule underneath, for tests that tap or scroll before capturing.
    val compose = composeRule()

    override fun apply(base: Statement, description: Description): Statement =
        compose.withTestActivity().apply(base, description)

    /**
     * Draws [content], lets [settleMillis] of animation time pass (things fading or sliding in,
     * covers loading), and saves app/build/outputs/roborazzi/[name].png.
     */
    fun captureScreen(name: String, settleMillis: Long = 1_000, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { ScreenshotFrame(content) }
        compose.mainClock.advanceTimeBy(settleMillis)
        compose.onRoot().captureRoboImage("$DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH/$name.png")
    }
}

// What every screenshot sits in: preview mode (so Coil draws the made-up covers instead of going to
// the network), Rezo's theme, a black page, and a Navigator and Toaster for screens that use them.
@Composable
private fun ScreenshotFrame(content: @Composable () -> Unit) {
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
