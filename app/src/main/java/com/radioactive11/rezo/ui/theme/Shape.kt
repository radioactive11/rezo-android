package com.radioactive11.rezo.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Corner radii. The token scale (tokens/spacing.css) plus the larger ones the iPhone specs use for
// cards and tiles. Use them like RoundedCornerShape(Radius.lg).
object Radius {
    val xs = 2.dp
    val art = 4.dp
    val sm = 6.dp
    val md = 8.dp // small covers in rows
    val lg = 12.dp // fields, larger row covers, grid covers
    val tile = 14.dp // covers in shelves
    val xl = 16.dp // buttons
    val card = 20.dp // cards (liner notes, latest release)
    val hero = 28.dp // big feature cards (Home's top 3)
}

// Material's shape roles, so built-in components get Rezo's corners. Buttons and chips stay pills.
val RezoShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.art),
    small = RoundedCornerShape(Radius.md),
    medium = RoundedCornerShape(Radius.lg),
    large = RoundedCornerShape(Radius.xl),
    extraLarge = RoundedCornerShape(Radius.hero),
)
