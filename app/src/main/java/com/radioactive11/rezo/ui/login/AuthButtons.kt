package com.radioactive11.rezo.ui.login

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.auth.SocialProvider
import com.radioactive11.rezo.ui.theme.Palette

/**
 * The ways in, stacked 10dp apart: "Continue with Google" (white), "Continue with Discord" (dark)
 * and "Continue with email" (a quiet text button that opens the email sheet). Same order as the
 * iPhone app and rezo-web.
 *
 * While Google or Discord is connecting ([connecting]), its button shows a spinner and says
 * "Connecting to Google…", and every button ignores taps until it's done ([busy]).
 */
@Composable
fun AuthButtons(
    connecting: SocialProvider?,
    busy: Boolean,
    onSignIn: (SocialProvider) -> Unit,
    onEmail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SocialProvider.entries.forEach { provider ->
            ProviderButton(
                provider = provider,
                connecting = connecting == provider,
                enabled = !busy,
                onClick = { onSignIn(provider) },
            )
        }
        TextButton(
            onClick = onEmail,
            enabled = !busy,
            colors = ButtonDefaults.textButtonColors(
                contentColor = Palette.gray200,
                disabledContentColor = Palette.gray200,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = EmailButtonHeight)
                .alpha(if (busy) WaitingAlpha else 1f),
        ) {
            Icon(painterResource(R.drawable.ic_mail), contentDescription = null, Modifier.size(LogoSize))
            Spacer(Modifier.width(LogoGap))
            Text(
                text = stringResource(R.string.login_continue_email),
                style = ButtonText.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

// Each provider's button follows its brand's rules. Google: its "light" button (white, a thin gray
// edge, near-black words) with the full-colour "G" left as it is. Discord: its Blurple symbol, also
// as it is, on Rezo's dark button.
@Composable
private fun ProviderButton(
    provider: SocialProvider,
    connecting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val style = when (provider) {
        SocialProvider.GOOGLE -> ProviderStyle(
            logo = R.drawable.logo_google,
            label = R.string.login_continue_google,
            busyLabel = R.string.login_connecting_google,
            container = GoogleFill,
            content = GoogleText,
            border = BorderStroke(1.dp, GoogleEdge),
        )
        SocialProvider.DISCORD -> ProviderStyle(
            logo = R.drawable.logo_discord,
            label = R.string.login_continue_discord,
            busyLabel = R.string.login_connecting_discord,
            container = Palette.surfaceActive,
            content = Palette.white,
            border = null,
        )
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        // Disabled only while another sign-in runs: the waiting buttons fade, the busy one doesn't.
        colors = ButtonDefaults.buttonColors(
            containerColor = style.container,
            contentColor = style.content,
            disabledContainerColor = style.container,
            disabledContentColor = style.content,
        ),
        border = style.border,
        contentPadding = PaddingValues(horizontal = 24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ProviderButtonHeight)
            .alpha(if (!enabled && !connecting) WaitingAlpha else 1f),
    ) {
        if (connecting) {
            CircularProgressIndicator(
                color = style.content,
                strokeWidth = 2.dp,
                modifier = Modifier.size(LogoSize),
            )
        } else {
            Image(painterResource(style.logo), contentDescription = null, Modifier.size(LogoSize))
        }
        Spacer(Modifier.width(LogoGap))
        Text(
            text = stringResource(if (connecting) style.busyLabel else style.label),
            style = ButtonText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private class ProviderStyle(
    @param:DrawableRes val logo: Int,
    @param:StringRes val label: Int,
    @param:StringRes val busyLabel: Int,
    val container: Color,
    val content: Color,
    val border: BorderStroke?,
)

// The design's 56dp buttons (Material's medium button height) and 46dp email button. Taller
// with very large text.
private val ProviderButtonHeight = 56.dp
private val EmailButtonHeight = 46.dp
private val LogoSize = 20.dp
private val LogoGap = 10.dp

// Buttons waiting for another sign-in to finish.
private const val WaitingAlpha = 0.5f

// Google's light sign-in button colours (developers.google.com/identity/branding-guidelines).
private val GoogleFill = Color(0xFFFFFFFF)
private val GoogleEdge = Color(0xFF747775)
private val GoogleText = Color(0xFF1F1F1F)

// The design's button text: 16sp in the phone's font (the design's 17pt SF Pro; Google asks for
// a plain sans like Roboto).
private val ButtonText
    @Composable get() = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)
