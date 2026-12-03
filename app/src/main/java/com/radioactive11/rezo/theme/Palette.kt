package com.radioactive11.rezo.theme

import androidx.compose.ui.graphics.Color

// Rezo's colours, from the design system (rezo-web/app/globals.css), the same as the iPhone app's
// Theme/Palette.swift. Dark theme only. Use them like Palette.gray400.
object Palette {
    val gray200 = Color(0xFFD6D6DB)
    val gray300 = Color(0xFFB8B8BF)
    val gray400 = Color(0xFF9B9BA3)
    val gray500 = Color(0xFF56565E)

    // Pulse, the one brand accent (playing state, focus, live).
    val pulse500 = Color(0xFFFF6A3D)

    val danger = Color(0xFFFF4D5E)
}
