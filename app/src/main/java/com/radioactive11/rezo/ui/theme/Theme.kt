package com.radioactive11.rezo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

// Rezo's colours on Material's colour roles, so built-in pieces (buttons, sheets, menus, the
// navigation bar, text fields) look like Rezo without restyling each one. Dark only, on every phone,
// whatever the phone's own light/dark setting is.
//
// The surface levels climb the gray ramp: the page is true black, cards are gray900, and things
// that sit on top (menus, sheets, dialogs) get lighter. Text on them is white or gray400.
val RezoColorScheme = darkColorScheme(
    // Pulse is the one accent: Play buttons, the current song, the selected tab, focus.
    primary = Palette.pulse500,
    onPrimary = Palette.black,
    primaryContainer = Palette.pulse700,
    onPrimaryContainer = Palette.white,
    inversePrimary = Palette.pulse600,

    // Rezo has no second accent, so the "secondary" roles are neutral grays. Material uses them for
    // tonal buttons and selected chips.
    secondary = Palette.gray200,
    onSecondary = Palette.black,
    secondaryContainer = Palette.gray700,
    onSecondaryContainer = Palette.white,

    tertiary = Palette.pulse300,
    onTertiary = Palette.black,
    tertiaryContainer = Palette.gray800,
    onTertiaryContainer = Palette.pulse300,

    background = Palette.black,
    onBackground = Palette.textPrimary,
    surface = Palette.black,
    onSurface = Palette.textPrimary,
    surfaceVariant = Palette.gray800,
    onSurfaceVariant = Palette.textSecondary,
    // Material lifts raised surfaces by tinting them with this. White keeps the lift neutral gray
    // instead of orange.
    surfaceTint = Palette.white,

    surfaceDim = Palette.black,
    surfaceBright = Palette.gray700,
    surfaceContainerLowest = Palette.black,
    surfaceContainerLow = Palette.gray950,
    surfaceContainer = Palette.gray900,
    surfaceContainerHigh = Palette.gray850,
    surfaceContainerHighest = Palette.gray800,

    inverseSurface = Palette.gray100,
    inverseOnSurface = Palette.gray900,

    error = Palette.danger,
    onError = Palette.black,
    errorContainer = Palette.danger.copy(alpha = 0.18f).compositeOver(Palette.black),
    onErrorContainer = Palette.danger,

    // Hairlines: outlined buttons and fields use outline, dividers use outlineVariant.
    outline = Palette.borderStrong,
    outlineVariant = Palette.borderSubtle,
    scrim = Color.Black,
)

@Composable
fun RezoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RezoColorScheme,
        typography = RezoTypography,
        shapes = RezoShapes,
        content = content,
    )
}
