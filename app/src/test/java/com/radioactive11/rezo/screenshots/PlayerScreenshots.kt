package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.player.PlayerState
import com.radioactive11.rezo.player.QueueState
import com.radioactive11.rezo.ui.player.MiniPlayerContent
import com.radioactive11.rezo.ui.player.NowPlayingActions
import com.radioactive11.rezo.ui.player.NowPlayingContent
import com.radioactive11.rezo.ui.player.PlayerSamples
import com.radioactive11.rezo.ui.player.QueueActions
import com.radioactive11.rezo.ui.player.QueueContent
import com.radioactive11.rezo.ui.player.SheetColor
import com.radioactive11.rezo.ui.shell.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

// The mini player (above a navigation bar, as the app shows it), Now Playing and the queue, with
// made-up songs.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun miniPlaying() = screenshots.captureScreen("player_mini_playing") { Mini(PlayerSamples.playing, at = 79.0) }

    @Test
    fun miniPaused() = screenshots.captureScreen("player_mini_paused") { Mini(PlayerSamples.paused, at = 150.0) }

    @Test
    fun miniLoading() = screenshots.captureScreen("player_mini_loading") { Mini(PlayerSamples.loading, at = 0.0) }

    @Test
    fun miniFailed() = screenshots.captureScreen("player_mini_failed") { Mini(PlayerSamples.failed, at = 0.0) }

    @Test
    fun nowPlaying() = screenshots.captureScreen("player_now_playing") {
        Full(PlayerSamples.playing, at = 79.0, liked = true)
    }

    @Test
    fun nowPlayingPreview() = screenshots.captureScreen("player_now_playing_preview") {
        Full(PlayerSamples.preview, at = 12.0)
    }

    @Test
    fun nowPlayingLongTitle() = screenshots.captureScreen("player_now_playing_long_title") {
        Full(PlayerSamples.long, at = 200.0)
    }

    @Test
    fun nowPlayingFailed() = screenshots.captureScreen("player_now_playing_failed") {
        Full(PlayerSamples.failed, at = 0.0)
    }

    @Test
    fun nowPlayingLyrics() = screenshots.captureScreen("player_now_playing_lyrics") {
        Full(PlayerSamples.playing, at = 79.0, lyricsOn = true)
    }

    // The sheet as it sits over Now Playing (drawn in place: a real sheet opens in its own window,
    // which a screenshot of the page doesn't include).
    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun queue() = screenshots.captureScreen("player_queue") { QueueOverPlayer(PlayerSamples.queue) }

    // Opens on the last played song, just above the one that's on (scroll up for the rest).
    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun queueWithPlayed() = screenshots.captureScreen("player_queue_played") {
        QueueOverPlayer(PlayerSamples.queueWithPlayed)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueOverPlayer(queue: QueueState) {
    Box(Modifier.fillMaxSize()) {
        Full(PlayerSamples.playing, at = 79.0)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
        Surface(
            color = SheetColor,
            contentColor = Color.White,
            shape = BottomSheetDefaults.ExpandedShape,
            modifier = Modifier.padding(top = 48.dp),
        ) {
            Column {
                BottomSheetDefaults.DragHandle(modifier = Modifier.align(Alignment.CenterHorizontally))
                QueueContent(queue, isPlaying = true, findingMore = true, actions = QueueActions())
            }
        }
    }
}

// The mini player where the app puts it: just above the navigation bar, at the bottom.
@Composable
private fun Mini(state: PlayerState, at: Double) {
    Box(Modifier.fillMaxSize()) {
        Text("Page", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(24.dp))
        Column(Modifier.align(Alignment.BottomCenter)) {
            MiniPlayerContent(
                state = state,
                position = { at },
                spinning = state.isPlaying,
                onExpand = {},
                onToggle = {},
                onNext = {},
                onPrevious = {},
            )
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == Tab.Home,
                        onClick = {},
                        icon = { Icon(painterResource(if (tab == Tab.Home) tab.selectedIcon else tab.icon), null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Full(state: PlayerState, at: Double, liked: Boolean = false, lyricsOn: Boolean = false) {
    NowPlayingContent(
        state = state,
        queue = PlayerSamples.queueFor(state),
        position = { at },
        liked = liked,
        hasLyrics = true,
        lyricsOn = lyricsOn,
        actions = NowPlayingActions(),
    )
}
