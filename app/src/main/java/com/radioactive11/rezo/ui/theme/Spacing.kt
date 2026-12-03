package com.radioactive11.rezo.ui.theme

import androidx.compose.ui.unit.dp

// Space between things, from tokens/spacing.css (space-1 … space-13), plus the handful of
// distances every screen repeats, named for what they're for.
object Spacing {
    val s1 = 2.dp
    val s2 = 4.dp
    val s3 = 6.dp
    val s4 = 8.dp
    val s5 = 12.dp
    val s6 = 16.dp
    val s7 = 20.dp
    val s8 = 24.dp
    val s9 = 32.dp
    val s10 = 40.dp
    val s11 = 48.dp
    val s12 = 64.dp
    val s13 = 80.dp

    // Left and right margin for text and rows.
    val screenEdge = 20.dp
    // Left and right margin for cards, which sit a little wider than text.
    val cardEdge = 16.dp
    // Between a section's title and its content.
    val sectionTitleGap = 12.dp
    // Between sections on a page.
    val sectionGap = 28.dp
    // Between items in a shelf (a sideways row of covers).
    val shelfGap = 12.dp
}

// Fixed sizes that several screens share.
object Sizes {
    // The smallest thing you can tap, Android's accessibility minimum.
    val touchTarget = 48.dp
    // Covers in song rows.
    val rowArtwork = 48.dp
    // Covers in shelves (Discography, More by, search results).
    val shelfCover = 140.dp
    // Round portraits in artist shelves.
    val artistPortrait = 96.dp
    // Play / Shuffle buttons under a page's header.
    val actionButtonHeight = 50.dp
}
