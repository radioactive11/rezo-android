package com.radioactive11.rezo.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.data.auth.AuthFailure
import com.radioactive11.rezo.data.auth.AuthResult
import com.radioactive11.rezo.data.auth.SocialProvider
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// What the login screen tells someone when a step fails. The words are in strings_login.xml (see
// LoginCopy.kt); the same copy as the iPhone app and rezo-web where they have it.
enum class LoginMessage {
    // Google or Discord said no: "Sign-in was cancelled. Try again."
    CANCELLED,

    // "We couldn't reach Google. Check your connection and try again." (Rezo for email.)
    NO_CONNECTION,

    // "That code didn't work. Try again."
    WRONG_CODE,

    // The code ran out (they last 10 minutes): "That code has expired. Send a new one."
    CODE_EXPIRED,

    // Clerk won't take the address: "That email address doesn't look right."
    INVALID_EMAIL,

    // Sending (or resending) the code went wrong some other way.
    CODE_NOT_SENT,

    // Anything else: "We couldn't sign you in. Try again."
    NOT_SIGNED_IN,
}

// A failed step: what to say, and which account it was about (for "We couldn't reach Google").
@Immutable
data class LoginProblem(val message: LoginMessage, val provider: SocialProvider? = null)

// The email sheet's steps: type your email, type the code, then signing in and signed in.
enum class EmailStep { EMAIL, CODE, SIGNING_IN, SIGNED_IN }

@Immutable
data class EmailSheetState(
    val step: EmailStep = EmailStep.EMAIL,
    val email: String = "",
    // Up to 6 digits.
    val code: String = "",
    // A code is being sent (Send code, or Resend code).
    val sending: Boolean = false,
    // Shown under the field or the code boxes.
    val problem: LoginProblem? = null,
    // Seconds until "Resend code" can be tapped again.
    val resendSeconds: Int = 0,
    // Counts wrong codes, so each one shakes the boxes (and buzzes) once.
    val wrongCodes: Int = 0,
) {
    // Good enough to send a code to (the same check as the design's prototype). Clerk has the last
    // word: an address it won't take comes back as INVALID_EMAIL.
    val emailLooksValid: Boolean
        get() = EmailPattern.matches(email.trim())

    companion object {
        const val CODE_LENGTH = 6
        private val EmailPattern = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]{2,}$""")
    }
}

@Immutable
data class LoginState(
    // Google or Discord while its sign-in page is open. The other buttons wait.
    val connecting: SocialProvider? = null,
    // Why the last Google or Discord sign-in failed, shown above the buttons.
    val problem: LoginProblem? = null,
    // The email sheet, while it's open.
    val emailSheet: EmailSheetState? = null,
) {
    // Something is in progress, so the buttons ignore taps (no double sign-ins).
    val busy: Boolean
        get() = connecting != null || emailSheet?.step == EmailStep.SIGNING_IN
}

// Signs people in with Google, Discord, or a code sent to their email, through AppGraph.auth. Once
// that's done, RezoApp sees the signed-in user and opens the app by itself.
class LoginViewModel : ViewModel() {
    private val auth = AppGraph.auth

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    // The "Resend in 0:30" countdown.
    private var countdown: Job? = null

    // The email address last typed, kept when the sheet is closed and opened again.
    private var lastEmail = ""

    init {
        // This ViewModel outlives the login screen (it belongs to the activity). Once someone is
        // signed in and the app has faded in over it, start afresh, so signing out later shows the
        // screen as new rather than mid sign-in.
        viewModelScope.launch {
            auth.user.filterNotNull().collectLatest {
                delay(RESET_DELAY_MILLIS)
                countdown?.cancel()
                lastEmail = ""
                _state.value = LoginState()
            }
        }
    }

    fun signIn(provider: SocialProvider) {
        if (_state.value.busy) return
        _state.update { it.copy(connecting = provider, problem = null) }
        viewModelScope.launch {
            val result = attempt { auth.signInWith(provider) }
            _state.update { state ->
                when (result) {
                    // Keep the button busy while the app fades in.
                    AuthResult.Done -> state
                    AuthResult.Cancelled, AuthResult.CodeSent -> state.copy(connecting = null)
                    is AuthResult.Failed -> state.copy(connecting = null, problem = socialProblem(result.reason, provider))
                }
            }
        }
    }

    fun openEmail() {
        if (_state.value.busy) return
        _state.update { it.copy(problem = null, emailSheet = EmailSheetState(email = lastEmail)) }
    }

    // Closing the sheet (✕, a tap outside, Back, or a swipe down). Not while signing in.
    fun closeEmail() {
        if (_state.value.emailSheet?.step == EmailStep.SIGNING_IN) return
        countdown?.cancel()
        _state.update { it.copy(emailSheet = null) }
    }

    fun onEmailChange(email: String) {
        lastEmail = email
        updateSheet { it.copy(email = email, problem = null) }
    }

    // "Send code", or Return on the keyboard.
    fun sendCode() {
        val sheet = _state.value.emailSheet ?: return
        if (sheet.step != EmailStep.EMAIL || sheet.sending || !sheet.emailLooksValid) return
        updateSheet { it.copy(sending = true, problem = null) }
        viewModelScope.launch {
            val result = attempt { auth.sendEmailCode(sheet.email.trim()) }
            updateSheet { now ->
                when (result) {
                    is AuthResult.Failed -> now.copy(sending = false, problem = LoginProblem(sendMessage(result.reason)))
                    AuthResult.Cancelled -> now.copy(sending = false)
                    else -> now.copy(step = EmailStep.CODE, code = "", sending = false, resendSeconds = RESEND_SECONDS)
                }
            }
            startCountdown()
        }
    }

    // Typing in the code boxes. The sixth digit sends the code off; there's no button.
    fun onCodeChange(text: String) {
        val sheet = _state.value.emailSheet ?: return
        if (sheet.step != EmailStep.CODE) return
        val code = text.filter(Char::isDigit).take(EmailSheetState.CODE_LENGTH)
        if (code == sheet.code) return
        // An expired code stays expired until a new one is sent, so keep saying so.
        val problem = sheet.problem?.takeIf { it.message == LoginMessage.CODE_EXPIRED }
        updateSheet { it.copy(code = code, problem = problem) }
        if (code.length == EmailSheetState.CODE_LENGTH) verify(code)
    }

    private fun verify(code: String) {
        updateSheet { it.copy(step = EmailStep.SIGNING_IN, problem = null) }
        viewModelScope.launch {
            val result = attempt { auth.verifyEmailCode(code) }
            if (result == AuthResult.Done) countdown?.cancel()
            updateSheet { now ->
                when (result) {
                    AuthResult.Done -> now.copy(step = EmailStep.SIGNED_IN)
                    AuthResult.Cancelled, AuthResult.CodeSent -> now.copy(step = EmailStep.CODE)
                    // The design keeps the digits, so a typo can be fixed without typing them all.
                    is AuthResult.Failed -> when (result.reason) {
                        AuthFailure.WRONG_CODE -> now.copy(
                            step = EmailStep.CODE,
                            problem = LoginProblem(LoginMessage.WRONG_CODE),
                            wrongCodes = now.wrongCodes + 1,
                        )
                        // No point waiting out the timer for a new one.
                        AuthFailure.CODE_EXPIRED -> now.copy(
                            step = EmailStep.CODE,
                            problem = LoginProblem(LoginMessage.CODE_EXPIRED),
                            resendSeconds = 0,
                        )
                        else -> now.copy(step = EmailStep.CODE, problem = LoginProblem(verifyMessage(result.reason)))
                    }
                }
            }
        }
    }

    // "Resend code": a new code to the same address, and the timer starts again.
    fun resendCode() {
        val sheet = _state.value.emailSheet ?: return
        if (sheet.step != EmailStep.CODE || sheet.sending || sheet.resendSeconds > 0) return
        updateSheet { it.copy(sending = true, problem = null) }
        viewModelScope.launch {
            val result = attempt { auth.resendEmailCode() }
            updateSheet { now ->
                when (result) {
                    is AuthResult.Failed -> now.copy(sending = false, problem = LoginProblem(sendMessage(result.reason)))
                    AuthResult.Cancelled -> now.copy(sending = false)
                    else -> now.copy(code = "", sending = false, resendSeconds = RESEND_SECONDS)
                }
            }
            startCountdown()
        }
    }

    // Back from the code step to the email step, to fix the address.
    fun backToEmail() {
        countdown?.cancel()
        updateSheet { it.copy(step = EmailStep.EMAIL, code = "", problem = null, resendSeconds = 0) }
    }

    // Counts resendSeconds down to 0, once a second (does nothing when it's already 0).
    private fun startCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            while ((_state.value.emailSheet?.resendSeconds ?: 0) > 0) {
                delay(1_000)
                updateSheet { it.copy(resendSeconds = (it.resendSeconds - 1).coerceAtLeast(0)) }
            }
        }
    }

    private fun updateSheet(change: (EmailSheetState) -> EmailSheetState) {
        _state.update { state -> state.emailSheet?.let { state.copy(emailSheet = change(it)) } ?: state }
    }

    // A sign-in step that throws instead of answering (it shouldn't) counts as a failed one.
    private suspend fun attempt(step: suspend () -> AuthResult): AuthResult = try {
        step()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        AuthResult.Failed(AuthFailure.OTHER)
    }

    private fun socialProblem(reason: AuthFailure, provider: SocialProvider) = when (reason) {
        AuthFailure.DENIED -> LoginProblem(LoginMessage.CANCELLED)
        AuthFailure.NO_CONNECTION -> LoginProblem(LoginMessage.NO_CONNECTION, provider)
        else -> LoginProblem(LoginMessage.NOT_SIGNED_IN)
    }

    private fun sendMessage(reason: AuthFailure) = when (reason) {
        AuthFailure.INVALID_EMAIL -> LoginMessage.INVALID_EMAIL
        AuthFailure.NO_CONNECTION -> LoginMessage.NO_CONNECTION
        else -> LoginMessage.CODE_NOT_SENT
    }

    private fun verifyMessage(reason: AuthFailure) = when (reason) {
        AuthFailure.NO_CONNECTION -> LoginMessage.NO_CONNECTION
        else -> LoginMessage.NOT_SIGNED_IN
    }

    private companion object {
        // The design's "Resend in 0:30".
        const val RESEND_SECONDS = 30

        // Longer than RezoApp's fade from the login screen to the app.
        const val RESET_DELAY_MILLIS = 1_000L
    }
}
