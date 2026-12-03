package com.radioactive11.rezo.player

import android.app.PendingIntent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.radioactive11.rezo.AppGraph

// Keeps the music going in the background. It puts the app's one player (PlayerController's) in a
// media session, and Media3 does the rest: the notification with its buttons, the lock screen,
// headphone and Bluetooth buttons, and running as a foreground service while music plays, so
// Android doesn't stop it. PlayerController binds it before the first song plays.
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession.Builder(this, AppGraph.player.sessionPlayer())
            .apply { openAppIntent()?.let(::setSessionActivity) }
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        // The player belongs to PlayerController and lives on; only the session goes.
        session?.release()
        session = null
        super.onDestroy()
    }

    // Tapping the notification opens the app where it was.
    private fun openAppIntent(): PendingIntent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
