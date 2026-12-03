package com.radioactive11.rezo.ui.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/**
 * Android 13 and newer only show the now-playing notification (with its controls, and the lock
 * screen's) if the person allows notifications. This asks once, the first time music starts
 * playing, when it's clearly for the music. Whatever they answer, it never asks again: they can
 * still turn it on in Settings. Older Android versions don't ask.
 */
@Composable
internal fun AskForNotificationsOnFirstPlay(playing: Boolean) {
    if (Build.VERSION.SDK_INT < 33 || LocalInspectionMode.current) return
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    // The answer needs no handling: the music plays either way.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(playing) {
        if (!playing || prefs.getBoolean(ASKED, false)) return@LaunchedEffect
        // Saved first, so even a dismissed dialog counts as asked.
        prefs.edit { putBoolean(ASKED, true) }
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(permission)
        }
    }
}

private const val PREFS = "player"
private const val ASKED = "asked_for_notifications"
