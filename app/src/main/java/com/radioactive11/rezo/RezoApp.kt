package com.radioactive11.rezo

import androidx.compose.animation.Crossfade
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.ToastHost
import com.radioactive11.rezo.ui.components.Toaster
import com.radioactive11.rezo.ui.login.LoginScreen
import com.radioactive11.rezo.ui.shell.AppShell
import com.radioactive11.rezo.ui.shell.Navigator
import com.radioactive11.rezo.ui.shell.open
import com.radioactive11.rezo.ui.shell.rememberNavigator
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.RezoTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

// What the app shows: nothing while Clerk loads the saved sign-in (so a signed-in person never sees
// the login screen flash), the login screen to someone signed out, and the app to someone signed
// in. Like the iPhone app's RootView.swift, it fades between them.
private enum class Stage { Loading, SignedOut, SignedIn }

@Composable
fun RezoApp() {
    RezoTheme {
        val loaded by AppGraph.auth.isLoaded.collectAsStateWithLifecycle()
        val user by AppGraph.auth.user.collectAsStateWithLifecycle()
        val stage = when {
            !loaded -> Stage.Loading
            user == null -> Stage.SignedOut
            else -> Stage.SignedIn
        }

        // One toast bar for the whole app. The player and library post their messages to
        // AppGraph.notices; this shows them, with their own Undo.
        val toaster = remember { Toaster() }
        LaunchedEffect(toaster) {
            AppGraph.notices.current.filterNotNull().collect { notice ->
                toaster.show(notice.text, notice.durationMs, notice.undo, busy = notice.busy)
            }
        }

        // A Surface, not a plain Box: it also makes text white by default (onBackground), as the
        // screenshot tests' frame does. Without it, text with no colour of its own comes out black.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Crossfade(targetState = stage, animationSpec = Motion.rezo(500), label = "signed in") { now ->
                when (now) {
                    Stage.Loading -> Unit
                    Stage.SignedOut -> CompositionLocalProvider(LocalToaster provides toaster) {
                        Box(Modifier.fillMaxSize()) {
                            LoginScreen()
                            ToastHost(toaster)
                        }
                    }
                    Stage.SignedIn -> {
                        val navigator = rememberNavigator()
                        OpenLinks(navigator)
                        AppShell(navigator = navigator, toaster = toaster)
                    }
                }
            }
        }
    }
}

// Opens rezo:// links (AppLink) in the signed-in app: the one that opened the app, one that came in
// on the login screen (once you've signed in) and any that come in while it's open. A link is only
// forgotten once it has opened, so one cut short (the phone turned while a song's album was being
// looked up) opens again here.
@Composable
private fun OpenLinks(navigator: Navigator) {
    val resources = LocalContext.current.resources
    LaunchedEffect(navigator) {
        AppGraph.links.pending.filterNotNull().collectLatest { link ->
            link.open(navigator, AppGraph.api, AppGraph.library, AppGraph.notices, resources)
            AppGraph.links.opened(link)
        }
    }
}
