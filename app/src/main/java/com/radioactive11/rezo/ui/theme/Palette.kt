package com.radioactive11.rezo.ui.theme

import androidx.compose.ui.graphics.Color

// Rezo's colours, from the design system (rezo-web/app/globals.css, the handoff's tokens/colors.css),
// the same as the iPhone app's Theme/Palette.swift. Dark theme only. Use them like Palette.gray400.
//
// Most screens should reach for MaterialTheme.colorScheme first (RezoTheme maps these onto it), and
// use Palette for the few tokens Material has no role for (the gray ramp, pulse shades, semantic
// colours, the see-through surfaces and borders).
object Palette {
    // Neutral ramp, dark first, on a true black base.
    val black = Color(0xFF000000)
    val gray950 = Color(0xFF0A0A0B)
    val gray900 = Color(0xFF111113)
    val gray850 = Color(0xFF18181B)
    val gray800 = Color(0xFF1F1F23)
    val gray700 = Color(0xFF2A2A2F)
    val gray600 = Color(0xFF3A3A40)
    val gray500 = Color(0xFF56565E)
    val gray400 = Color(0xFF9B9BA3)
    val gray300 = Color(0xFFB8B8BF)
    val gray200 = Color(0xFFD6D6DB)
    val gray100 = Color(0xFFEDEDF0)
    val white = Color(0xFFFFFFFF)

    // Pulse, the one brand accent (playing state, focus, live).
    val pulse300 = Color(0xFFFFB08F)
    val pulse400 = Color(0xFFFF8A63)
    val pulse500 = Color(0xFFFF6A3D)
    val pulse600 = Color(0xFFE8521F)
    val pulse700 = Color(0xFFB83C12)
    val pulseAlpha15 = Color(0x26FF6A3D)

    // Semantic colours.
    val green500 = Color(0xFF3DDC84)
    val amber500 = Color(0xFFFFC145)
    val red500 = Color(0xFFFF4D5E)
    val blue500 = Color(0xFF5AA9FF)

    // What the colours are for. Prefer these names in screens: they say why.
    val accent = pulse500
    val accentHover = pulse400
    val accentSoft = pulseAlpha15
    val success = green500
    val warning = amber500
    val danger = red500
    val info = blue500

    val textPrimary = white
    val textSecondary = gray400
    val textTertiary = gray500
    val textInverse = black

    val surfaceCard = gray900
    val surfaceRaised = gray800
    val surfaceInput = gray850
    val surfaceButton = gray800

    // See-through layers, for things drawn over artwork or other content.
    val surfaceHover = Color(0x0FFFFFFF) // white 6%
    val surfaceActive = Color(0x1AFFFFFF) // white 10%: chips, secondary buttons, fields
    val surfaceOverlay = Color(0x99000000) // black 60%: dimming behind sheets
    val glass = Color(0xB8111113) // gray900 at 72%: bars over content

    // The "now playing" veil over a cover: black 45%, so white bars on top stay readable.
    val artworkVeil = Color(0x73000000)

    // Hairlines: dividers, card edges, field outlines.
    val borderSubtle = Color(0x14FFFFFF) // white 8%
    val borderDefault = Color(0x24FFFFFF) // white 14%
    val borderStrong = Color(0x47FFFFFF) // white 28%

    // Where a cover sits while it loads (the iPhone app's RemoteImage placeholder).
    val artworkPlaceholder = gray800
}
