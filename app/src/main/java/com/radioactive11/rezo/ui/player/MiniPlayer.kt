package com.radioactive11.rezo.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * The mini player (handoff 09_mini_player_31c). The app frame puts it just above the navigation
 * bar on every tab. It reads the player's state itself, and draws nothing until something has
 * played, so the bar below it moves down to the bottom. Tapping it calls [onExpand], which slides
 * Now Playing up.
 *
 * Stand-in until it's built: a plain strip, always shown, so the frame can be tried.
 */
@Composable
fun MiniPlayer(onExpand: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onExpand)
            .padding(horizontal = Spacing.screenEdge),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("MiniPlayer", style = MaterialTheme.typography.titleMedium)
    }
}
