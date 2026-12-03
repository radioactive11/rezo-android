package com.radioactive11.rezo.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.components.BarIconButton
import com.radioactive11.rezo.ui.components.formatDuration
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.delay

// What the email sheet can ask the ViewModel to do.
@Immutable
class EmailSheetActions(
    val onEmailChange: (String) -> Unit = {},
    val onSendCode: () -> Unit = {},
    val onCodeChange: (String) -> Unit = {},
    val onResend: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/**
 * Passwordless sign-in in a Material bottom sheet (handoff 30a's "Email sheet"): your email, then
 * the 6-digit code sent to it, then "Signing you in…" and "You're in." An address with no account
 * makes one. It can't be closed while it's signing in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailSheet(state: EmailSheetState, actions: EmailSheetActions) {
    ModalBottomSheet(
        onDismissRequest = actions.onClose,
        sheetState = rememberEmailSheetState(state),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        scrimColor = Palette.surfaceOverlay,
    ) {
        // On the code step, Back goes back to the email step rather than closing the sheet.
        BackHandler(enabled = state.step == EmailStep.CODE, onBack = actions.onBack)
        // How many wrong codes have shaken the boxes. Kept here, as the code step is drawn afresh
        // after each try, so it shakes once per wrong code.
        val shaken = remember { mutableIntStateOf(state.wrongCodes) }
        Column(Modifier.padding(start = Spacing.s8, end = Spacing.s8, bottom = Spacing.s8)) {
            // No way out while signing in.
            if (state.step == EmailStep.EMAIL || state.step == EmailStep.CODE) {
                SheetHeader(showBack = state.step == EmailStep.CODE, onBack = actions.onBack, onClose = actions.onClose)
            }
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    (fadeIn(Motion.rezo(Motion.SLOW)) + slideInVertically(Motion.rezo(Motion.SLOW)) { it / 12 })
                        .togetherWith(fadeOut(Motion.rezo(Motion.FAST)))
                        .using(SizeTransform(clip = false))
                },
                label = "email step",
            ) { step ->
                when (step) {
                    EmailStep.EMAIL -> EmailStepContent(state, actions)
                    EmailStep.CODE -> CodeStepContent(state, actions, shaken)
                    EmailStep.SIGNING_IN, EmailStep.SIGNED_IN -> SigningInContent(done = step == EmailStep.SIGNED_IN)
                }
            }
        }
    }
}

// The sheet opens fully (no half-way stop) and stays open while signing in.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberEmailSheetState(state: EmailSheetState): SheetState {
    val step by rememberUpdatedState(state.step)
    return rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { it != SheetValue.Hidden || step != EmailStep.SIGNING_IN },
    )
}

@Composable
private fun SheetHeader(showBack: Boolean, onBack: () -> Unit, onClose: () -> Unit) {
    // The icons line up with the text below; their 48dp touch areas stick out a little.
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            BarIconButton(
                R.drawable.ic_arrow_back,
                stringResource(R.string.components_back),
                onBack,
                modifier = Modifier.offset(x = -IconInset),
            )
        }
        Spacer(Modifier.weight(1f))
        BarIconButton(
            R.drawable.ic_close,
            stringResource(R.string.login_close),
            onClose,
            modifier = Modifier.offset(x = IconInset),
        )
    }
}

// Step 1: "What's your email?"
@Composable
private fun EmailStepContent(state: EmailSheetState, actions: EmailSheetActions) {
    val focus = remember { FocusRequester() }
    // After the sheet has slid up, as in the design, so the keyboard comes up with it.
    LaunchedEffect(Unit) {
        delay(FocusDelayMillis)
        focus.requestFocus()
    }
    val problem = state.problem?.text()

    Column {
        StepTitle(stringResource(R.string.login_email_title))
        StepBody(stringResource(R.string.login_email_body))
        Spacer(Modifier.height(Spacing.s7))
        WhiteSelection {
            OutlinedTextField(
                value = state.email,
                onValueChange = actions.onEmailChange,
                placeholder = { Text(stringResource(R.string.login_email_placeholder)) },
                singleLine = true,
                isError = problem != null,
                supportingText = problem?.let { { Text(it) } },
                shape = RoundedCornerShape(Radius.xl),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Palette.surfaceHover,
                    unfocusedContainerColor = Palette.surfaceHover,
                    errorContainerColor = Palette.surfaceHover,
                    focusedBorderColor = Palette.white,
                    unfocusedBorderColor = Palette.borderDefault,
                    cursorColor = Palette.white,
                    focusedPlaceholderColor = Palette.gray500,
                    unfocusedPlaceholderColor = Palette.gray500,
                ),
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Send,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onSend = { actions.onSendCode() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { contentType = ContentType.EmailAddress },
            )
        }
        Spacer(Modifier.height(Spacing.s5))
        WhiteButton(
            text = stringResource(R.string.login_send_code),
            enabled = state.emailLooksValid,
            busy = state.sending,
            onClick = actions.onSendCode,
        )
    }
}

// Step 2: "Check your inbox" and the six code boxes.
@Composable
private fun CodeStepContent(state: EmailSheetState, actions: EmailSheetActions, shaken: MutableIntState) {
    val haptics = rememberHaptics()
    val shake = remember { Animatable(0f) }
    // Each wrong code shakes the boxes (three times, 8dp) and buzzes, keeping the digits.
    LaunchedEffect(state.wrongCodes) {
        if (state.wrongCodes <= shaken.intValue) return@LaunchedEffect
        shaken.intValue = state.wrongCodes
        haptics.error()
        shake.snapTo(0f)
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = ShakeMillis
                val leg = ShakeMillis / 6
                8f at leg
                -8f at leg * 2
                8f at leg * 3
                -8f at leg * 4
                8f at leg * 5
            },
        )
    }

    Column {
        StepTitle(stringResource(R.string.login_code_title))
        val template = stringResource(R.string.login_code_body, EmailMark)
        StepBody(
            buildAnnotatedString {
                val at = template.indexOf(EmailMark)
                append(template.substring(0, at.coerceAtLeast(0)))
                withStyle(SpanStyle(color = Palette.white)) { append(state.email.trim()) }
                if (at >= 0) append(template.substring(at + EmailMark.length))
            },
        )
        Spacer(Modifier.height(Spacing.s7))
        val problem = state.problem?.text()
        CodeBoxes(
            code = state.code,
            error = problem,
            onCodeChange = actions.onCodeChange,
            modifier = Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = Spacing.s4)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
        ) {
            Text(
                text = problem.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            ResendButton(state, actions.onResend)
        }
    }
}

// The six boxes are one text field, so the keyboard's number pad and the phone's "fill in the code
// from your messages / email" both work. The box for the next digit has a white edge.
@Composable
private fun CodeBoxes(code: String, error: String?, onCodeChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(FocusDelayMillis)
        focus.requestFocus()
    }
    // The field's own copy of the digits. The ViewModel has the last word (it clears them after a
    // new code is sent, say), and hears about every change.
    val field = rememberTextFieldState(code)
    val latestCode by rememberUpdatedState(code)
    val latestOnChange by rememberUpdatedState(onCodeChange)
    LaunchedEffect(code) {
        if (field.text.toString() != code) field.setTextAndPlaceCursorAtEnd(code)
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { typed -> if (typed != latestCode) latestOnChange(typed) }
    }
    val label = stringResource(R.string.login_code_label)
    val digitStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = with(LocalDensity.current) { 26.dp.toSp() },
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        fontFeatureSettings = "tnum",
        color = Palette.white,
    )

    BasicTextField(
        state = field,
        inputTransformation = DigitsOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                contentType = ContentType.SmsOtpCode
                contentDescription = label
                if (error != null) error(error)
            },
        decorator = { innerTextField ->
            // The typed text itself is there for the keyboard and TalkBack, but not seen.
            Box(Modifier.alpha(0f)) { innerTextField() }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                repeat(EmailSheetState.CODE_LENGTH) { k ->
                    val active = focused && k == code.length
                    val edge = when {
                        error != null -> MaterialTheme.colorScheme.error
                        active -> Palette.white
                        else -> Palette.borderDefault
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(CodeBoxHeight)
                            .background(Palette.surfaceHover, CodeBoxShape)
                            .border(1.dp, edge, CodeBoxShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(k)?.toString().orEmpty(), style = digitStyle)
                    }
                }
            }
        },
    )
}

// Digits only, six at most (pasting a longer code keeps its first six).
private val DigitsOnly = InputTransformation.byValue { _, proposed ->
    proposed.filter(Char::isDigit).take(EmailSheetState.CODE_LENGTH)
}

// "Resend in 0:30", counting down, then a "Resend code" button.
@Composable
private fun ResendButton(state: EmailSheetState, onResend: () -> Unit) {
    when {
        state.sending -> CircularProgressIndicator(
            color = Palette.white,
            strokeWidth = 2.dp,
            modifier = Modifier.padding(horizontal = Spacing.s5).size(18.dp),
        )
        state.resendSeconds > 0 -> Text(
            text = stringResource(R.string.login_resend_in, formatDuration(state.resendSeconds * 1_000L)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Its words line up with the boxes' right edge.
        else -> TextButton(
            onClick = onResend,
            modifier = Modifier.offset(x = IconInset),
            colors = ButtonDefaults.textButtonColors(contentColor = Palette.white),
        ) {
            Text(stringResource(R.string.login_resend), style = MaterialTheme.typography.labelLarge)
        }
    }
}

// Step 3: a spinner, then a tick. RezoApp opens the app as soon as the sign-in is done.
@Composable
private fun SigningInContent(done: Boolean) {
    val haptics = rememberHaptics()
    LaunchedEffect(done) { if (done) haptics.success() }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.s4, bottom = Spacing.s5),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .background(if (done) Palette.white else Palette.surfaceActive, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Palette.black, modifier = Modifier.size(32.dp))
            } else {
                CircularProgressIndicator(
                    color = Palette.white,
                    trackColor = Palette.surfaceActive,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(
            text = stringResource(if (done) R.string.login_signed_in else R.string.login_signing_in),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier
                .padding(top = Spacing.s6)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun StepTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun StepBody(text: String) = StepBody(buildAnnotatedString { append(text) })

@Composable
private fun StepBody(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.s3),
    )
}

// The design's white "Send code" capsule: dim until the email looks right, a spinner while sending.
@Composable
private fun WhiteButton(text: String, enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    Button(
        onClick = { if (!busy) onClick() },
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Palette.white,
            contentColor = Palette.black,
            disabledContainerColor = Palette.borderDefault,
            disabledContentColor = Palette.white.copy(alpha = 0.4f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(color = Palette.black, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
        }
    }
}

// White text selection and handles in the email field (the theme's are orange; the design keeps
// the accent off this screen).
@Composable
private fun WhiteSelection(content: @Composable () -> Unit) {
    val colors = TextSelectionColors(handleColor = Palette.white, backgroundColor = Palette.white.copy(alpha = 0.3f))
    CompositionLocalProvider(LocalTextSelectionColors provides colors, content = content)
}

// Stands in for the email address in login_code_body, which is drawn in white.
private const val EmailMark = "\u0000"

private const val FocusDelayMillis = 420L
private const val ShakeMillis = 420

// How far a 48dp icon button's icon (or a text button's words) sits in from its edge.
private val IconInset = 12.dp

private val CodeBoxHeight = 60.dp
private val CodeBoxShape = RoundedCornerShape(Radius.tile)
