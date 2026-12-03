package com.radioactive11.rezo.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.radioactive11.rezo.AppConfig
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.auth.SocialProvider
import com.radioactive11.rezo.ui.components.PreviewSurface
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing
import kotlin.math.min

// The signed-out screen (handoff 08_login_30a, "Cover flow"): covers turning over, the brand line,
// and the ways in. One screen handles both sign-up and log-in. RezoApp shows it instead of the app
// until someone signs in, and switches to the app by itself once they have.
@Composable
fun LoginScreen(modifier: Modifier = Modifier) {
    val viewModel: LoginViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val emailActions = remember(viewModel) {
        EmailSheetActions(
            onEmailChange = viewModel::onEmailChange,
            onSendCode = viewModel::sendCode,
            onCodeChange = viewModel::onCodeChange,
            onResend = viewModel::resendCode,
            onBack = viewModel::backToEmail,
            onClose = viewModel::closeEmail,
        )
    }
    LoginContent(
        state = state,
        onSignIn = viewModel::signIn,
        onEmail = viewModel::openEmail,
        emailActions = emailActions,
        modifier = modifier,
    )
}

/**
 * Draws the login screen for [state]. Positions follow the design (a 402 × 874 iPhone), scaled to
 * the screen's size. The covers are at the top and the buttons at the bottom, and on a screen too
 * short for both (or with very large text) the whole page scrolls.
 */
@Composable
fun LoginContent(
    state: LoginState,
    onSignIn: (SocialProvider) -> Unit,
    onEmail: () -> Unit,
    emailActions: EmailSheetActions,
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
        val scale = min(maxWidth / DesignWidth, (maxHeight - unscaled) / (DesignContent - FixedHeight))
            .coerceIn(0.6f, 1.15f)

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
                    contentDescription = stringResource(R.string.login_rezo),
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
                // Above the buttons, so they don't move under the finger that just tapped one.
                ProblemLine(state.problem)
                AuthButtons(
                    connecting = state.connecting,
                    busy = state.busy,
                    onSignIn = onSignIn,
                    onEmail = onEmail,
                )
                LegalText(Modifier.padding(top = 14.dp).fillMaxWidth())
            }
        }

        state.emailSheet?.let { sheet -> EmailSheet(sheet, emailActions) }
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

// Why the last Google or Discord sign-in failed. Nothing when the person closed the page themselves.
@Composable
private fun ProblemLine(problem: LoginProblem?) {
    // Keeps the words while the line folds away.
    val shown = remember { ShownProblem() }
    if (problem != null) shown.last = problem
    AnimatedVisibility(
        visible = problem != null,
        enter = fadeIn(Motion.rezo(Motion.SLOW)) + expandVertically(Motion.rezo(Motion.SLOW)),
        exit = fadeOut(Motion.rezo(Motion.BASE)) + shrinkVertically(Motion.rezo(Motion.BASE)),
    ) {
        Text(
            text = shown.last?.text().orEmpty(),
            style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.s5)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

private class ShownProblem {
    var last: LoginProblem? = null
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

// The design's content from the top of the screen to its bottom margin, without its one spare gap
// (60pt between the album's name and the headline).
private val DesignContent = 813.dp

// Of that, what doesn't scale: the buttons (56 + 10 + 56 + 10 + 46), the gap and the legal line.
private val FixedHeight = 209.dp

// At least this much between the album's name and the headline.
private val MinGap = 16.dp

// Below the legal line, as designed.
private val BottomMargin = 42.dp

private val LogoHeight = 24.dp
private const val LogoAspect = 484f / 684f

// Keeps the buttons a comfortable width on tablets and in landscape.
private val MaxBlockWidth = 480.dp

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun LoginPreview() {
    PreviewSurface(Modifier.padding(0.dp)) {
        LoginContent(LoginSamples.signedOut, onSignIn = {}, onEmail = {}, emailActions = EmailSheetActions())
    }
}

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun LoginNoConnectionPreview() {
    PreviewSurface {
        LoginContent(LoginSamples.noConnection, onSignIn = {}, onEmail = {}, emailActions = EmailSheetActions())
    }
}
