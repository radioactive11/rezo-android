package com.radioactive11.rezo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Small taps you feel under your finger, named for when to use them (the iPhone app's Haptics).
 * Get one with `val haptics = rememberHaptics()`, then `haptics.tap()`.
 *
 * Compose picks the closest effect each phone supports, so older phones get a simpler buzz and
 * phones with haptics turned off get nothing.
 */
@Stable
class Haptics(private val feedback: HapticFeedback) {
    // A button press: play, pause, next, previous.
    fun tap() = feedback.performHapticFeedback(HapticFeedbackType.ContextClick)

    // A firmer press, for something that moves the whole screen (closing Now Playing, Play on a page).
    fun thud() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)

    // Picking an option: a genre chip, an artist filter, a tab.
    fun select() = feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)

    // Switching something on or off: shuffle, repeat, lyrics, like, follow.
    fun toggle(on: Boolean) =
        feedback.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

    // Something worked: added to the library, a playlist saved.
    fun success() = feedback.performHapticFeedback(HapticFeedbackType.Confirm)

    // Something failed: a wrong sign-in code.
    fun error() = feedback.performHapticFeedback(HapticFeedbackType.Reject)
}

@Composable
fun rememberHaptics(): Haptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { Haptics(feedback) }
}
