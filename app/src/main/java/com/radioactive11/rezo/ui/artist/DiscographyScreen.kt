package com.radioactive11.rezo.ui.artist

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// Every release by an artist: All / Albums / Singles & EPs over a grid of covers (the iPhone app's
// DiscographyView), from Route.Discography. Stand-in until it's built.
@Composable
fun DiscographyScreen(artistId: String, artistName: String?, modifier: Modifier = Modifier) {
    ScreenPlaceholder("DiscographyScreen", modifier, mapOf("artistId" to artistId, "artistName" to artistName))
}
