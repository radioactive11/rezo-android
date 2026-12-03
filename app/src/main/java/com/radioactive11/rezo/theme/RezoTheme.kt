package com.radioactive11.rezo.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Wraps every screen so built-in pieces (text, buttons, sheets) use Rezo's colours. Dark only, on
// every phone, whatever the phone's own light/dark setting is.
private val colors = darkColorScheme(
    primary = Palette.pulse500,
    background = Color.Black,
    surface = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    error = Palette.danger,
)

@Composable
fun RezoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
