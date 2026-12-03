package com.radioactive11.rezo.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

// How things move, from tokens/effects.css and the iPhone app's Theme/Motion.swift.
object Motion {
    // The design system's easing, cubic-bezier(.2, .8, .2, 1): quick to start, gentle to settle.
    val EaseOut: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    // cubic-bezier(.6, 0, .2, 1), for things that move from one place to another on screen.
    val EaseInOut: Easing = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)

    // Durations in milliseconds.
    const val FAST = 120 // presses, small colour changes
    const val BASE = 200 // most changes (a ring changing colour, a cover fading in)
    const val SLOW = 360 // bigger changes (content swapping, a row expanding)
    const val CONTENT_SWAP = 300 // Home's "filter by artist": fade and rise
    const val SHEET = 450 // Now Playing sliding up or down, the mini player appearing
    const val TOAST = 300 // a notice rising in

    // How far a pressed card shrinks (--press-scale).
    const val PRESS_SCALE = 0.97f

    // The easing as a ready-to-use animation: animateFloatAsState(x, Motion.rezo(Motion.BASE)).
    fun <T> rezo(durationMillis: Int = BASE): FiniteAnimationSpec<T> = tween(durationMillis, easing = EaseOut)
}

// True when the phone's "Remove animations" setting is on (Settings > Accessibility), Android's
// version of iOS's Reduce Motion. Use it to swap moving things (spinning discs, equalizer bars,
// shimmering placeholders) for still ones.
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
