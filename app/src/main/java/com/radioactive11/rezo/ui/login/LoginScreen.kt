package com.radioactive11.rezo.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.clerk.api.ui.ClerkColors
import com.clerk.api.ui.ClerkDesign
import com.clerk.api.ui.ClerkTheme
import com.clerk.api.ui.ClerkTypography
import com.clerk.api.ui.ClerkTypographyDefaults
import com.clerk.ui.auth.AuthMode
import com.clerk.ui.auth.AuthView
import com.radioactive11.rezo.AppConfig
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.theme.Geist
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlin.math.min

// The signed-out screen. First Rezo's welcome (handoff 08_login_30a, "Cover flow": covers turning
// over and the brand line), then Clerk's own sign-in and sign-up screens, in Rezo's colours, for the
// signing in itself (Google, Discord, email and whatever else is on for the Clerk instance). The
// welcome's buttons open them; their close button or Back comes back. RezoApp shows this instead of
// the app until someone signs in, and opens the app by itself once they have.
//
// Google uses Android's own account picker (One Tap) when this app is registered in the Google
// Cloud project of Clerk's Google client (package name + signing key's SHA-1); otherwise Clerk falls
// back to the browser.
@Composable
fun LoginScreen(modifier: Modifier = Modifier) {
    // Which of Clerk's screens is open; null for the welcome. Kept across rotation and while the
    // browser is open for Google or Discord.
    var clerk by rememberSaveable { mutableStateOf<AuthMode?>(null) }
    // Out here, so the same album is in the middle on the way back.
    val flowState = rememberCoverFlowState(FeaturedRecord.all.size)

    // Clerk's own pages (the code, another method) handle Back first; from its first page, Back
    // returns to the welcome.
    BackHandler(enabled = clerk != null) { clerk = null }

    AnimatedContent(
        targetState = clerk,
        transitionSpec = { fadeIn(Motion.rezo(Motion.BASE)) togetherWith fadeOut(Motion.rezo(Motion.BASE)) },
        modifier = modifier.fillMaxSize(),
        label = "login page",
    ) { mode ->
        if (mode == null) {
            WelcomeContent(
                // Clerk works out whether they're new or coming back.
                onGetStarted = { clerk = AuthMode.SignInOrUp },
                onHaveAccount = { clerk = AuthMode.SignIn },
                flowState = flowState,
            )
        } else {
            ClerkAuth(mode, onClose = { clerk = null })
        }
    }
}

// Clerk's screens in Rezo's look, with a close button back to the welcome.
@Composable
private fun ClerkAuth(mode: AuthMode, onClose: () -> Unit) {
    AuthView(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        clerkTheme = RezoClerkTheme,
        logo = {
            Image(painterResource(R.drawable.logo_rezo), contentDescription = stringResource(R.string.app_name))
        },
        isDismissible = true,
        onDismiss = onClose,
        mode = mode,
    )
}

/**
 * Rezo's welcome: the logo, the cover flow and the album in the middle at the top; the headline, the
 * two ways in and the legal line at the bottom. Positions follow the design (a 402 × 874 iPhone),
 * scaled to the screen's size; on a screen too short for both (or with very large text) the whole
 * page scrolls.
 */
@Composable
fun WelcomeContent(
    onGetStarted: () -> Unit,
    onHaveAccount: () -> Unit,
    modifier: Modifier = Modifier,
    records: List<FeaturedRecord> = FeaturedRecord.all,
    flowState: CoverFlowState = rememberCoverFlowState(records.size),
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val record = records[flowState.index]
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // How much the design's measurements grow or shrink: 1 on the design's phone, a little
        // more on a bigger one, less on a short one, so everything fits without scrolling. The
        // buttons and the legal line keep their size (they're for fingers and reading), so the
        // rest makes room for them, and for a navigation bar taller than the design's margin.
        val unscaled = FixedHeight + MinGap + max(0.dp, navigationBar + Spacing.s6 - BottomMargin)
        val scale = min(maxWidth / DesignWidth, (maxHeight - unscaled) / ScaledHeight).coerceIn(0.6f, 1.15f)

        LoginBackground(record.color, Modifier.matchParentSize())

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The top: logo, covers, and the album in the middle. Measured from the top of the
            // screen, as in the design, but never under the status bar.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(max(68.dp * scale, statusBar + Spacing.s5)))
                Image(
                    painter = painterResource(R.drawable.logo_rezo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(width = LogoHeight * scale * LogoAspect, height = LogoHeight * scale),
                )
                Spacer(Modifier.height(54.dp * scale))
                CoverFlow(records, flowState, coverSize = 204.dp * scale)
                Spacer(Modifier.height(62.dp * scale))
                NowShowing(record, Modifier.padding(horizontal = 40.dp * scale))
            }

            // The bottom: headline, buttons and the legal line, 42dp above the bottom edge (or
            // clear of the navigation bar, if that's taller).
            Column(
                Modifier
                    .widthIn(max = MaxBlockWidth)
                    .padding(horizontal = Spacing.screenEdge)
                    .padding(top = MinGap, bottom = max(BottomMargin * scale, navigationBar + Spacing.s6)),
            ) {
                Headline(scale)
                Spacer(Modifier.height(32.dp * scale))
                WaysIn(onGetStarted, onHaveAccount)
                LegalText(Modifier.padding(top = 14.dp).fillMaxWidth())
            }
        }
    }
}

// The album in the middle, under the covers. Rises in each time it changes. TalkBack hears it from
// the cover flow instead.
@Composable
private fun NowShowing(record: FeaturedRecord, modifier: Modifier = Modifier) {
    val rise = with(LocalDensity.current) { 10.dp.roundToPx() }
    AnimatedContent(
        targetState = record,
        transitionSpec = {
            (fadeIn(Motion.rezo(500)) + slideInVertically(Motion.rezo(500)) { rise }) togetherWith fadeOut(snap())
        },
        contentKey = { it.id },
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
        label = "now showing",
    ) { showing ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = showing.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = showing.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.s1),
            )
        }
    }
}

// "All the music. / None of the ads." in Geist, 40 set solid, the second line light and gray.
// Display text: it keeps its size whatever the phone's text size, and shrinks only to fit.
@Composable
private fun Headline(scale: Float) {
    val size = with(LocalDensity.current) { (40.dp * scale.coerceAtMost(1.1f)).toSp() }
    val first = stringResource(R.string.login_headline_first)
    val second = stringResource(R.string.login_headline_second)
    Text(
        text = buildAnnotatedString {
            append(first)
            append('\n')
            withStyle(SpanStyle(fontWeight = FontWeight.Light, color = Palette.gray300)) { append(second) }
        },
        style = MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.SemiBold,
            lineHeight = 1.em,
            letterSpacing = (-0.045).em,
            textAlign = TextAlign.Center,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
        maxLines = 2,
        autoSize = TextAutoSize.StepBased(minFontSize = size * 0.7f, maxFontSize = size, stepSize = 1.sp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() },
    )
}

// "Get started" (the design's white button, which reads on every album's colour) and "I already
// have an account" (a quiet text button), 10dp apart.
@Composable
private fun WaysIn(onGetStarted: () -> Unit, onHaveAccount: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onGetStarted,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.white, contentColor = Palette.black),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MainButtonHeight),
        ) {
            Text(stringResource(R.string.login_get_started), style = ButtonText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(
            onClick = onHaveAccount,
            colors = ButtonDefaults.textButtonColors(contentColor = Palette.gray200),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TextButtonHeight),
        ) {
            Text(stringResource(R.string.login_have_account), style = ButtonText.copy(fontWeight = FontWeight.Medium))
        }
    }
}

// "By continuing you agree to Rezo's Terms and Privacy Policy." Each name opens its page in the
// browser once AppConfig has its address; until then it's plain white text. Like the iPhone app's
// LegalText.
@Composable
private fun LegalText(modifier: Modifier = Modifier) {
    val template = stringResource(R.string.login_legal, TermsMark, PrivacyMark)
    val terms = stringResource(R.string.login_terms)
    val privacy = stringResource(R.string.login_privacy)
    Text(
        text = legalCopy(template, terms to AppConfig.TERMS_URL, privacy to AppConfig.PRIVACY_URL),
        // Lines of even length when it wraps, as designed.
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp, lineBreak = LineBreak.Heading),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

// The legal line with its two names in white, as links when they have an address.
private fun legalCopy(template: String, vararg names: Pair<String, String?>): AnnotatedString = buildAnnotatedString {
    val marks = listOf(TermsMark, PrivacyMark)
    var rest = template
    while (rest.isNotEmpty()) {
        val next = marks.mapNotNull { mark -> rest.indexOf(mark).takeIf { it >= 0 }?.let { it to mark } }.minByOrNull { it.first }
        if (next == null) {
            append(rest)
            break
        }
        append(rest.substring(0, next.first))
        val (name, url) = names[marks.indexOf(next.second)]
        val white = SpanStyle(color = Palette.white)
        if (url != null) {
            withLink(LinkAnnotation.Url(url, TextLinkStyles(style = white))) { append(name) }
        } else {
            withStyle(white) { append(name) }
        }
        rest = rest.substring(next.first + next.second.length)
    }
}

// Stand in for the two names in login_legal while it's split up.
private const val TermsMark = "\u0001"
private const val PrivacyMark = "\u0002"

// The design's screen (an iPhone 16 Pro), which positions are measured on.
private val DesignWidth = 402.dp

// The part of the design that scales: from the top of the screen to the headline's end, less the
// one spare gap (60pt between the album's name and the headline).
private val ScaledHeight = 604.dp

// What doesn't scale: the buttons (56 + 10 + 46) and the legal line (14 + 17).
private val FixedHeight = 143.dp

// At least this much between the album's name and the headline.
private val MinGap = 16.dp

// Below the legal line, as designed.
private val BottomMargin = 42.dp

private val LogoHeight = 24.dp
private const val LogoAspect = 484f / 684f

// Keeps the buttons a comfortable width on tablets and in landscape.
private val MaxBlockWidth = 480.dp

// The design's 56dp main button (Material's medium button height) and 46dp text button. Taller
// with very large text.
private val MainButtonHeight = 56.dp
private val TextButtonHeight = 46.dp

// The design's button text: 16sp.
private val ButtonText
    @Composable get() = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)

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

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun WelcomePreview() {
    PreviewSurface(Modifier.padding(0.dp)) {
        WelcomeContent(onGetStarted = {}, onHaveAccount = {})
    }
}
