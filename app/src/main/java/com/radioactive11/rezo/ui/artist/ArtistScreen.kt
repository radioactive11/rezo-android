package com.radioactive11.rezo.ui.artist

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// An artist's page (handoff 03_artist_20a), from Route.Artist. [name] shows in the header before
// the page loads, when the link that opened it knew it. Stand-in until it's built.
@Composable
fun ArtistScreen(id: String, name: String?, modifier: Modifier = Modifier) {
    ScreenPlaceholder("ArtistScreen", modifier, mapOf("id" to id, "name" to name))
}
