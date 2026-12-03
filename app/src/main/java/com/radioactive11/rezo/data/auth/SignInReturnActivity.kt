package com.radioactive11.rezo.data.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Where the sign-in page sends people back to the app (clerk://com.radioactive11.rezo.callback).
// It stands in for Clerk's own receiver (SSOReceiverActivity, removed in AndroidManifest.xml) to
// work around a race in Clerk 1.5.1:
//
// When the sign-in page answers instantly (Google, when Chrome already knows the account), Chrome
// closes its tab by itself. Clerk's receiver then passes the answer on to Clerk's sign-in screen,
// but that screen comes back to the front first, sees no answer yet, takes it as "cancelled" and
// forgets the sign-in. The answer then arrives to nothing and is dropped: you're back at the login
// screen, signed out. Discord didn't hit it, because you tap through its page and Chrome keeps the
// tab open.
//
// Android brings Clerk's screen back before this one even starts, so the answer can't be handed
// over in time. Instead Auth.finishSignIn() passes it to Clerk (which completes it when it's still
// waiting) and, when Clerk dropped it, finishes the sign-in itself with Clerk's public API.
class SignInReturnActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri != null) {
            // In the app's scope, so it carries on after this screen closes.
            AppGraph.scope.launch {
                try {
                    AppGraph.auth.finishSignIn(uri)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Couldn't finish signing in: ${e.message}")
                }
            }
        }
        // Back to Rezo, closing the browser tab and Clerk's sign-in screen above it (Chrome keeps
        // the tab open when the page needed a tap, as Discord's does).
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }

    private companion object {
        const val TAG = "SignInReturn"
    }
}
