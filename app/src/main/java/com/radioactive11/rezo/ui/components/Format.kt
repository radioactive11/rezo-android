package com.radioactive11.rezo.ui.components

import android.icu.text.CompactDecimalFormat
import java.util.Locale

// Numbers and times the way people read them, in the phone's language.

// Play counts and followers, short: 2400000 → "2.4M", 980000 → "980K" (the iPhone app's
// .formatted(.number.notation(.compactName))).
fun formatCount(value: Long, locale: Locale = Locale.getDefault()): String =
    CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(value)

// A song's length or position, like the iPhone app: 208000 ms → "3:28", an hour or more → "1:02:03".
fun formatDuration(millis: Long, locale: Locale = Locale.getDefault()): String {
    val seconds = millis.coerceAtLeast(0) / 1000
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) {
        String.format(locale, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(locale, "%d:%02d", minutes, rest)
    }
}
