package com.radioactive11.rezo.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clerk.api.ui.ClerkColors
import com.clerk.api.ui.ClerkDesign
import com.clerk.api.ui.ClerkTheme
import com.clerk.api.ui.ClerkTypography
import com.clerk.api.ui.ClerkTypographyDefaults
import com.clerk.ui.auth.AuthView
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Geist
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius

// The login screen, shown when nobody is signed in: Clerk's own sign-in and sign-up screens
// (Google, Discord, email and whatever else is turned on for the Clerk instance), in Rezo's
// colours. When someone signs in, RezoApp sees it and opens the app, so nothing happens here.
//
// Google uses Android's own account picker (One Tap) when this app is registered in the Google
// Cloud project of Clerk's Google client (package name + signing key's SHA-1); otherwise Clerk falls
// back to the browser.
@Composable
fun LoginScreen(modifier: Modifier = Modifier) {
    AuthView(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        clerkTheme = RezoClerkTheme,
        logo = {
            Image(painterResource(R.drawable.logo_rezo), contentDescription = stringResource(R.string.app_name))
        },
        // There's nothing behind it to go back to.
        isDismissible = false,
    )
}

// Rezo's look for Clerk's screens: dark only (the same colours whatever the phone's setting),
// Pulse orange as the one accent, Geist for headings.
private val RezoClerkColors = ClerkColors(
    primary = Palette.pulse500,
    primaryForeground = Palette.black,
    background = Palette.black,
    foreground = Palette.white,
    mutedForeground = Palette.gray400,
    muted = Palette.gray900,
    input = Palette.gray850,
    inputForeground = Palette.white,
    border = Palette.borderDefault,
    ring = Palette.pulse500,
    neutral = Palette.white,
    secondaryButtonBackground = Palette.gray800,
    secondaryButtonForeground = Palette.white,
    danger = Palette.red500,
    success = Palette.green500,
    warning = Palette.amber500,
    shadow = Palette.black,
)

private val RezoClerkTheme = ClerkTheme(
    colors = RezoClerkColors,
    lightColors = RezoClerkColors,
    darkColors = RezoClerkColors,
    typography = ClerkTypography(
        displaySmall = ClerkTypographyDefaults.displaySmall.copy(fontFamily = Geist),
        headlineLarge = ClerkTypographyDefaults.headlineLarge.copy(fontFamily = Geist),
        headlineMedium = ClerkTypographyDefaults.headlineMedium.copy(fontFamily = Geist),
        headlineSmall = ClerkTypographyDefaults.headlineSmall.copy(fontFamily = Geist),
        titleMedium = ClerkTypographyDefaults.titleMedium.copy(fontFamily = Geist),
        titleSmall = ClerkTypographyDefaults.titleSmall.copy(fontFamily = Geist),
    ),
    design = ClerkDesign(borderRadius = Radius.lg, logoMaxHeight = 44.dp),
)
