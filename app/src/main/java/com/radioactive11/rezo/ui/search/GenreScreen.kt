package com.radioactive11.rezo.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// A genre's chart (handoff 06_genre_23c), from Route.Genre. [name] and [imageUrl] (its #1 album's
// cover) let the header show before the chart loads. Stand-in until it's built.
@Composable
fun GenreScreen(id: String, name: String, imageUrl: String?, modifier: Modifier = Modifier) {
    ScreenPlaceholder("GenreScreen", modifier, mapOf("id" to id, "name" to name, "imageUrl" to imageUrl))
}
