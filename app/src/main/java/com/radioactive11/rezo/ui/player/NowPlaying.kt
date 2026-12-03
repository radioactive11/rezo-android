package com.radioactive11.rezo.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.player.lyrics.LyricsView
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * Now Playing, full screen over the whole app, tab bar included (handoff 02_now_playing_19b). The
 * app frame always composes it on top and says whether it's up with [expanded]; it animates itself
 * in and out. It reads the player's state itself.
 *
 * It handles Android's back while expanded (back calls [onCollapse]), so back closes it instead of
 * leaving the page underneath. Swiping it down should call [onCollapse] too. Opening a page from it
 * (Go to album) goes through LocalNavigator.current.open(…), which also closes it.
 * LocalNavigator.current.consumeLyricsRequest() says whether to start on the lyrics.
 *
 * Stand-in until it's built.
 */
@Composable
fun NowPlayingOverlay(expanded: Boolean, onCollapse: () -> Unit) {
    BackHandler(enabled = expanded, onBack = onCollapse)
    AnimatedVisibility(
        visible = expanded,
        enter = slideInVertically(tween(Motion.SHEET, easing = Motion.EaseOut)) { it },
        exit = slideOutVertically(tween(Motion.SHEET, easing = Motion.EaseOut)) { it },
    ) {
        // A Surface also stops taps from reaching the page underneath.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.safeDrawingPadding().padding(Spacing.screenEdge),
            ) {
                Text("NowPlayingOverlay", style = MaterialTheme.typography.headlineLarge)
                LyricsView(Modifier.fillMaxWidth().weight(1f))
                OutlinedButton(onClick = onCollapse) {
                    Text(stringResource(R.string.shell_placeholder_close))
                }
            }
        }
    }
}
