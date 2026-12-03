package com.radioactive11.rezo.ui.artist

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

// Android's share sheet for a page's link (the iPhone app's ShareLink). [title] is the subject, for
// apps that use one (email), and the heading on the sheet's preview.
internal fun Context.shareLink(url: String, title: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, url)
        .putExtra(Intent.EXTRA_SUBJECT, title)
        .putExtra(Intent.EXTRA_TITLE, title)
    try {
        startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Nothing on the phone can share.
    }
}
