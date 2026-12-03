package com.radioactive11.rezo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R

// Geist, Rezo's typeface, for display, headline and title text. The bundled file is Geist's variable
// font, so each weight below is the same file with its weight axis set, not a separate file.
// Android 8 (the app's oldest) is the first version that can set a variable font's axes.
private fun geist(weight: FontWeight) = Font(
    resId = R.font.geist,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Geist = FontFamily(
    geist(FontWeight.Light),
    geist(FontWeight.Normal),
    geist(FontWeight.Medium),
    geist(FontWeight.SemiBold),
    geist(FontWeight.Bold),
    geist(FontWeight.ExtraBold),
)

// Everyday text (body and labels) uses the phone's own font, like the iPhone app uses SF Pro.
private val PhoneFont = FontFamily.Default

// The type scale. Sizes come from the handoff (tokens/typography.css and the iPhone specs), fitted to
// Material's roles so built-in components (top bars, buttons, chips, the navigation bar) pick them up:
//
// - display: big page titles over artwork (an artist's name, an album title on its cover)
// - headline: page titles ("Library") and section titles ("Trending", "Popular")
// - title: top bar titles, row and tile titles (a song's name), card titles
// - body: paragraphs (a bio, liner notes) and the second line of rows ("Artist · 1.2M")
// - label: buttons, chips, the navigation bar, captions and small caps labels
//
// Geist's tight tracking (letter spacing) from the tokens: display -0.035em, headings -0.02em.
val RezoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 60.sp, lineHeight = 63.sp, letterSpacing = (-0.05).em,
    ),
    displayMedium = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 40.sp, lineHeight = 42.sp, letterSpacing = (-0.035).em,
    ),
    displaySmall = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.04).em,
    ),
    headlineLarge = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.03).em,
    ),
    headlineMedium = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.03).em,
    ),
    headlineSmall = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.025).em,
    ),
    titleLarge = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.02).em,
    ),
    titleMedium = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.01).em,
    ),
    titleSmall = TextStyle(
        fontFamily = Geist, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = (-0.005).em,
    ),
    bodyLarge = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PhoneFont, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.04.em,
    ),
)
