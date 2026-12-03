package com.radioactive11.rezo.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// A playlist, Liked songs included (handoff 07_playlist_25b), from Route.Playlist. [name] shows
// before it loads; [startEditing] opens it ready to edit (a menu's "Edit playlist"). Stand-in until
// it's built.
@Composable
fun PlaylistScreen(id: String, name: String?, startEditing: Boolean, modifier: Modifier = Modifier) {
    ScreenPlaceholder("PlaylistScreen", modifier, mapOf("id" to id, "name" to name, "startEditing" to startEditing))
}
