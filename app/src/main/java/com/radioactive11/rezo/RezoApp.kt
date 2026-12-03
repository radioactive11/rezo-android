package com.radioactive11.rezo

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.ui.shell.AppShell
import com.radioactive11.rezo.ui.theme.RezoTheme

// The app's first screen. For now it always shows the signed-in app frame. Later it shows the login
// screen to someone signed out and the app to someone signed in, like the iPhone app's RootView.swift.
@Composable
fun RezoApp() {
    RezoTheme {
        AppShell()
    }
}
