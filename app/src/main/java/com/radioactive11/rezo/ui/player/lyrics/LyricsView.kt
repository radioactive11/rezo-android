package com.radioactive11.rezo.ui.player.lyrics

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The current song's lyrics, synced to the music, inside Now Playing (the iPhone app's
 * Player/LyricsView.swift). It reads the player's state and the lyrics itself; Now Playing gives it
 * its space with [modifier].
 *
 * Stand-in until it's built.
 */
@Composable
fun LyricsView(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text("LyricsView", style = MaterialTheme.typography.titleMedium)
    }
}
