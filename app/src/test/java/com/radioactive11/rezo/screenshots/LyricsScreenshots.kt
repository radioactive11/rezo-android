package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH
import com.github.takahirom.roborazzi.captureRoboImage
import com.radioactive11.rezo.player.LyricsState
import com.radioactive11.rezo.ui.player.lyrics.LyricsContent
import com.radioactive11.rezo.ui.player.lyrics.LyricsSamples
import com.radioactive11.rezo.ui.theme.RezoTheme
import com.radioactive11.rezo.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The synced lyrics at several moments of a song, drawn where Now Playing puts them: over the
// blurred, darkened cover (a stand-in gradient here), below the top bar, above the title.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricsScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun beforeFirstLine() = capture("lyrics_before_first_line", LyricsSamples.INTRO_MS)

    @Test
    fun midLine() = capture("lyrics_mid_line", LyricsSamples.MID_LINE_MS)

    @Test
    fun lineTimed() = capture("lyrics_line_timed", LyricsSamples.LINE_TIMED_MS)

    @Test
    fun instrumentalBreak() = capture("lyrics_break", LyricsSamples.BREAK_MS)

    @Test
    fun reduceMotion() = capture("lyrics_reduce_motion", LyricsSamples.MID_LINE_MS, reduceMotion = true)

    @Test
    fun loading() = screenshots.captureScreen("lyrics_loading") { InNowPlaying { LyricsContent(LyricsState.Loading, { 0.0 }, false, {}, it) } }

    @Test
    fun unavailable() = screenshots.captureScreen("lyrics_unavailable") {
        InNowPlaying { LyricsContent(LyricsState.Unavailable, { 0.0 }, false, {}, it) }
    }

    // Playing: the lyrics have just started moving to the next line, the rows further down a
    // little behind the ones above.
    @Test
    fun gliding() {
        val clock = screenshots.compose.mainClock
        var startedAt = -1L
        screenshots.captureScreen("lyrics_gliding", settleMillis = 1_800) {
            InNowPlaying {
                LyricsContent(
                    state = LyricsState.Ready(LyricsSamples.lines),
                    positionMs = {
                        if (startedAt < 0) startedAt = clock.currentTime
                        LyricsSamples.BEFORE_SECOND_LINE_MS + (clock.currentTime - startedAt)
                    },
                    playing = true,
                    onSeek = {},
                    modifier = it,
                )
            }
        }
    }

    // Scrolled back up a few lines: the following pauses and "Back to now" shows.
    @Test
    fun scrolledAway() {
        val compose = screenshots.compose
        compose.mainClock.autoAdvance = false
        compose.setContent { Frame { Ready(LyricsSamples.LATER_MS) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(LYRICS).performTouchInput { swipeDown(startY = centerY - 200f, endY = centerY + 300f) }
        compose.mainClock.advanceTimeBy(1_200)
        compose.onRoot().captureRoboImage("$DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH/lyrics_scrolled_away.png")
    }

    private fun capture(name: String, ms: Double, reduceMotion: Boolean = false) =
        screenshots.captureScreen(name) { Ready(ms, reduceMotion) }

    @Composable
    private fun Ready(ms: Double, reduceMotion: Boolean = false) {
        InNowPlaying {
            LyricsContent(
                state = LyricsState.Ready(LyricsSamples.lines),
                positionMs = { ms },
                playing = false,
                onSeek = {},
                modifier = it,
                reduceMotion = reduceMotion,
            )
        }
    }

    // The lyrics' place in Now Playing, roughly: the cover's area, with lyrics on.
    @Composable
    private fun InNowPlaying(lyrics: @Composable (Modifier) -> Unit) {
        Box(Modifier.fillMaxSize().background(BlurredCover)) {
            Column {
                Box(Modifier.fillMaxWidth().height(96.dp))
                lyrics(Modifier.fillMaxWidth().height(500.dp).testTag(LYRICS))
                Text(
                    "Saltwater Letters",
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.padding(horizontal = Spacing.s8, vertical = Spacing.s6),
                )
            }
        }
    }

    // ScreenshotRule's frame, for the test that scrolls before capturing.
    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            RezoTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
    }

    private companion object {
        const val LYRICS = "lyrics"

        // A cover blurred, at 45% brightness, more saturated: deep teal into plum.
        val BlurredCover = Brush.verticalGradient(
            0f to Color(0xFF0E1F26),
            0.5f to Color(0xFF1C1430),
            1f to Color(0xFF0B0B0C),
        )
    }
}
