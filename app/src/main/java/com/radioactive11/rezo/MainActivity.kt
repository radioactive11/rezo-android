package com.radioactive11.rezo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.radioactive11.rezo.ui.shell.AppLink

// The app's starting point: Android opens this when someone taps Rezo's icon, or a rezo:// link
// (see AppLink). There's only ever one (launchMode singleTop), so a link that comes in while the app
// is open arrives in onNewIntent instead.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw under the status and navigation bars on every Android version, the way Android 15
        // and newer always do, so the app looks the same everywhere. "dark" means light icons
        // (time, battery) for Rezo's dark screens, even when the phone itself is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Only a fresh start: after the phone turns (or Android brings the app back), the link
        // that opened it has already been opened.
        if (savedInstanceState == null) receiveLink(intent)
        setContent { RezoApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveLink(intent)
    }

    // Hands a rezo:// link to the app, which opens it now, or once you've signed in. Reopening the
    // app from the recent apps list repeats the intent that first opened it, so that one's skipped.
    private fun receiveLink(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        AppLink.parse(intent.dataString)?.let(AppGraph.links::receive)
    }
}
