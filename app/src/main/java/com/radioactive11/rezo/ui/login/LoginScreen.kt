package com.radioactive11.rezo.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.radioactive11.rezo.ui.shell.ScreenPlaceholder

// The signed-out screen: cover flow and sign-in (handoff 08_login_30a). Shown instead of the app
// frame until someone signs in. Stand-in until it's built.
@Composable
fun LoginScreen(modifier: Modifier = Modifier) {
    ScreenPlaceholder("LoginScreen", modifier, samplePages = false)
}
