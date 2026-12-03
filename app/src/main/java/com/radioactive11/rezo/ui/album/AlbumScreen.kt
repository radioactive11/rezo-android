package com.radioactive11.rezo.ui.album

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// An album, EP or single (handoff 04_album_21b), from Route.Album. [title] shows before the page
// loads, when the link that opened it knew it. Stand-in until it's built.
@Composable
fun AlbumScreen(id: String, title: String?, modifier: Modifier = Modifier) {
    ScreenPlaceholder("AlbumScreen", modifier, mapOf("id" to id, "title" to title))
}
