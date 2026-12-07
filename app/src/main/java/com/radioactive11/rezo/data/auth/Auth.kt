package com.radioactive11.rezo.data.auth

import android.content.Context
import com.clerk.api.Clerk
import com.clerk.api.auth.types.VerificationType
import com.clerk.api.network.model.error.ClerkErrorResponse
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.network.serialization.errorMessage
import com.clerk.api.signin.SignIn
import com.clerk.api.signin.verifyCode
import com.clerk.api.signup.SignUp
import com.clerk.api.signup.sendEmailCode
import com.clerk.api.signup.verifyCode
import com.clerk.api.sso.OAuthProvider
import com.clerk.api.sso.OAuthResult
import com.clerk.api.sso.SSOCancellationException
import com.clerk.api.user.User
import com.radioactive11.rezo.AppConfig
import com.radioactive11.rezo.data.api.ApiError
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.clerk.api.signin.reload

// The person using the app, as the screens need them: from Clerk's user.
data class AppUser(
    // Clerk's user id ("user_…"), also rezo-srv's.
    val id: String,
    // "Priya Shah", or null when they gave no name.
    val name: String?,
    val email: String?,
    // Their photo. Clerk gives everyone one: a plain avatar when they haven't set a photo.
    val imageUrl: String?,
    // They set (or their Google or Discord account has) a photo of their own.
    val hasPhoto: Boolean,
    // One letter for an avatar without a photo: their first name's, else their email's.
    val initial: String,
)

// The accounts people sign up or log in with, in button order: Google first, then Discord. Each
// also has to be turned on in Clerk's SSO connections.
enum class SocialProvider { GOOGLE, DISCORD }

// How a sign-in step went.
sealed interface AuthResult {
    // Signed in: `Auth.user` becomes the person and the app opens.
    data object Done : AuthResult

    // The 6-digit code is on its way to the email address.
    data object CodeSent : AuthResult

    // The person closed the sign-in page themselves: nothing went wrong, so nothing to say.
    data object Cancelled : AuthResult

    // `message` is Clerk's own explanation, when it gave one (for an inline error under a field).
    data class Failed(val reason: AuthFailure, val message: String? = null) : AuthResult
}

enum class AuthFailure {
    // Google or Discord said no (the person refused access): "Sign-in was cancelled. Try again."
    DENIED,

    // No connection: "We couldn't reach Google. Check your connection and try again."
    NO_CONNECTION,

    // "That code didn't work. Try again."
    WRONG_CODE,

    // The code ran out (they last 10 minutes): send a new one.
    CODE_EXPIRED,

    // The email address isn't one Clerk accepts.
    INVALID_EMAIL,

    // Clerk wants something this app doesn't ask for (a name, a password…).
    INCOMPLETE,

    // Anything else: "We couldn't sign you in. Try again."
    OTHER,
}

// Signing in and out, on top of Clerk (the same Clerk instance as rezonance.in and the iPhone
// app). Clerk keeps the session on the phone, so a returning user goes straight in.
class Auth(scope: CoroutineScope) {
    // The signed-in person, or null when signed out (or before Clerk has loaded).
    val user: StateFlow<AppUser?> = Clerk.userFlow
        .map { it?.toAppUser() }
        .stateIn(scope, SharingStarted.Eagerly, Clerk.userFlow.value?.toAppUser())

    // False until Clerk has loaded its saved state: until then `user` isn't known yet, so show a
    // blank screen rather than the login screen.
    val isLoaded: StateFlow<Boolean> = Clerk.isInitialized

    // The email sign-in that's waiting for its code: a sign-in for an existing account, or a
    // sign-up for a new one. One screen handles both, as with Google and Discord.
    private var emailFlow: EmailFlow? = null

    private sealed interface EmailFlow {
        val email: String

        data class LogIn(override val email: String, val signIn: SignIn) : EmailFlow
        data class Join(override val email: String, val signUp: SignUp) : EmailFlow
    }

    // Signs up or logs in with Google or Discord. Clerk opens the provider's page in the browser,
    // then creates the session. Logging in without an account signs you up instead (and the other
    // way round).
    suspend fun signInWith(provider: SocialProvider): AuthResult {
        if (provider == SocialProvider.GOOGLE) {
            // Google: Android's own account picker (One Tap), no browser. It's quicker, and it
            // avoids a Clerk bug where an instant Google answer in the browser gets dropped (see
            // SignInReturnActivity). It needs Google's sign-in on the phone and this app registered
            // in the Google Cloud project of Clerk's Google client (package name + signing key);
            // where it can't run, the browser takes over below.
            when (val oneTap = Clerk.auth.signInWithGoogleOneTap()) {
                is ClerkResult.Success ->
                    return if (oneTap.value.isComplete) AuthResult.Done else AuthResult.Failed(AuthFailure.INCOMPLETE)
                is ClerkResult.Failure -> {
                    if (oneTap.isUserCancel()) return AuthResult.Cancelled
                    // Clerk's servers answered: a real sign-in failure, not One Tap being unavailable.
                    if (oneTap.error != null) return failure(oneTap)
                    Log.i(TAG, "Google One Tap unavailable, using the browser: ${oneTap.throwable?.javaClass?.simpleName}")
                }
            }
        }
        val oauth = when (provider) {
            SocialProvider.GOOGLE -> OAuthProvider.GOOGLE
            SocialProvider.DISCORD -> OAuthProvider.DISCORD
        }
        socialSignInStartedAt = SystemClock.elapsedRealtime()
        return when (val result = Clerk.auth.signInWithOAuth(oauth)) {
            is ClerkResult.Success -> if (result.value.isComplete) AuthResult.Done else AuthResult.Failed(AuthFailure.INCOMPLETE)
            is ClerkResult.Failure -> failure(result)
        }
    }

    // When the last Google or Discord sign-in started (the phone's uptime clock), for
    // finishSignIn's safety check.
    private var socialSignInStartedAt = Long.MIN_VALUE / 2

    // The sign-in page's answer (clerk://com.radioactive11.rezo.callback?…), from
    // SignInReturnActivity. Clerk usually finishes the sign-in itself, and signInWith() returns
    // Done. But Clerk 1.5.1 sometimes drops the answer (its sign-in screen gives up first: see
    // SignInReturnActivity), and signInWith() has already returned Cancelled. The sign-in still
    // went through on Clerk's side, so it's finished here the way Clerk does it: reload the sign-in
    // with the answer's one-time nonce. Then Clerk has a session, `user` becomes the person and the
    // app opens.
    //
    // Only right after this app started a Google or Discord sign-in, and only while still signed
    // out with that sign-in unfinished. Clerk's servers check the nonce against this phone's own
    // sign-in, so another app can't slip in a different account.
    suspend fun finishSignIn(uri: Uri) {
        Clerk.auth.handle(uri)
        val nonce = uri.getQueryParameter("rotating_token_nonce")?.takeIf { it.isNotBlank() } ?: return
        val recent = SystemClock.elapsedRealtime() - socialSignInStartedAt < RECOVERY_WINDOW_MS
        val signIn = Clerk.auth.currentSignIn
        if (!recent || Clerk.userFlow.value != null || signIn == null || signIn.status == SignIn.Status.COMPLETE) return
        val finished = when (val reloaded = signIn.reload(rotatingTokenNonce = nonce)) {
            is ClerkResult.Success -> reloaded.value
            is ClerkResult.Failure -> {
                Log.w(TAG, "Couldn't finish a dropped sign-in: ${reloaded.code()}")
                return
            }
        }
        // A finished sign-in has made a session, but nobody is signed in on the phone until that
        // session is switched on, which Clerk's own flow does as its last step.
        val sessionId = finished.createdSessionId ?: uri.getQueryParameter("created_session_id")
        if (finished.status != SignIn.Status.COMPLETE || sessionId == null) {
            Log.w(TAG, "A dropped sign-in didn't finish: ${finished.status}")
            return
        }
        when (val active = Clerk.auth.setActive(sessionId)) {
            is ClerkResult.Success -> Log.i(TAG, "Finished a sign-in Clerk had dropped")
            is ClerkResult.Failure -> Log.w(TAG, "Couldn't switch on the new session: ${active.code()}")
        }
    }

    // Email, step 1: sends a 6-digit code to `email`. An address with no account starts a sign-up
    // instead, which also sends a code. Also "Resend code".
    suspend fun sendEmailCode(email: String): AuthResult {
        val address = email.trim()
        emailFlow = null
        when (val signIn = Clerk.auth.signInWithOtp { this.email = address }) {
            is ClerkResult.Success -> {
                emailFlow = EmailFlow.LogIn(address, signIn.value)
                return AuthResult.CodeSent
            }
            is ClerkResult.Failure -> if (signIn.code() != "form_identifier_not_found") return failure(signIn)
        }
        // No account with that address: a new one, verified with a code (not a link).
        val signUp = when (val created = Clerk.auth.signUp { this.email = address }) {
            is ClerkResult.Success -> created.value
            is ClerkResult.Failure -> return failure(created)
        }
        return when (val sent = signUp.sendEmailCode()) {
            is ClerkResult.Success -> {
                emailFlow = EmailFlow.Join(address, sent.value)
                AuthResult.CodeSent
            }
            is ClerkResult.Failure -> failure(sent)
        }
    }

    // Sends a new code to the same address.
    suspend fun resendEmailCode(): AuthResult {
        val email = emailFlow?.email ?: return AuthResult.Failed(AuthFailure.OTHER)
        return sendEmailCode(email)
    }

    // Email, step 2: checks the code and, when it's right, signs in.
    suspend fun verifyEmailCode(code: String): AuthResult {
        return when (val flow = emailFlow) {
            null -> AuthResult.Failed(AuthFailure.OTHER)
            is EmailFlow.LogIn -> when (val result = flow.signIn.verifyCode(code)) {
                is ClerkResult.Success ->
                    if (result.value.status == SignIn.Status.COMPLETE) done() else AuthResult.Failed(AuthFailure.INCOMPLETE)
                is ClerkResult.Failure -> failure(result)
            }
            is EmailFlow.Join -> when (val result = flow.signUp.verifyCode(code, VerificationType.EMAIL)) {
                is ClerkResult.Success ->
                    if (result.value.status == SignUp.Status.COMPLETE) done() else AuthResult.Failed(AuthFailure.INCOMPLETE)
                is ClerkResult.Failure -> failure(result)
            }
        }
    }

    // Signs out on this phone. AppGraph then stops the music and clears the library.
    suspend fun signOut() {
        emailFlow = null
        Clerk.auth.signOut()
    }

    // A fresh session token for rezo-srv (`Authorization: Bearer …`), or null when signed out.
    // Throws ApiError when there's a session but its token can't be had (no connection).
    suspend fun token(): String? {
        if (Clerk.activeSession == null) return null
        return when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            is ClerkResult.Failure -> throw ApiError(0, result.errorMessage)
        }
    }

    private fun done(): AuthResult {
        emailFlow = null
        return AuthResult.Done
    }

    private fun failure(result: ClerkResult.Failure<ClerkErrorResponse>): AuthResult {
        if (result.throwable is SSOCancellationException) return AuthResult.Cancelled
        val reason = when (result.code()) {
            "oauth_access_denied" -> AuthFailure.DENIED
            "form_code_incorrect" -> AuthFailure.WRONG_CODE
            "verification_expired" -> AuthFailure.CODE_EXPIRED
            "form_param_format_invalid", "form_identifier_invalid" -> AuthFailure.INVALID_EMAIL
            else -> if (result.throwable is IOException) AuthFailure.NO_CONNECTION else AuthFailure.OTHER
        }
        return AuthResult.Failed(reason, result.error?.errors?.firstOrNull()?.longMessage)
    }

    private fun ClerkResult.Failure<ClerkErrorResponse>.code(): String? = error?.errors?.firstOrNull()?.code

    // The person closed Google's account picker. Clerk reports that as its own (internal)
    // CredentialFlowException.UserCancelled, so it's recognised by name.
    private fun ClerkResult.Failure<ClerkErrorResponse>.isUserCancel(): Boolean =
        throwable?.javaClass?.simpleName == "UserCancelled"

    // True once there's a session. Anything else needs a step this app doesn't ask for.
    private val OAuthResult.isComplete: Boolean
        get() = when (val outcome = outcome) {
            is OAuthResult.Outcome.SignIn -> outcome.signIn.status == SignIn.Status.COMPLETE
            is OAuthResult.Outcome.SignUp -> outcome.signUp.status == SignUp.Status.COMPLETE
            OAuthResult.Outcome.Empty -> false
        }

    companion object {
        private const val TAG = "Auth"

        // How long after starting a Google or Discord sign-in a dropped answer is still finished.
        private const val RECOVERY_WINDOW_MS = 10 * 60 * 1000L

        // Starts Clerk. Called once, from RezoApplication.onCreate. The Google and Discord pages
        // send people back to clerk://com.radioactive11.rezo.callback (Clerk's default), which has
        // to be on the Clerk instance's allowlist for mobile SSO redirects.
        fun initialize(context: Context) {
            Clerk.initialize(context, AppConfig.CLERK_PUBLISHABLE_KEY)
        }
    }
}

private fun User.toAppUser(): AppUser {
    val email = primaryEmailAddress?.emailAddress
    val name = listOfNotNull(firstName, lastName).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
    return AppUser(
        id = id,
        name = name,
        email = email,
        imageUrl = imageUrl.ifEmpty { null },
        hasPhoto = hasImage,
        initial = (firstName?.ifEmpty { null } ?: email ?: "?").take(1).uppercase(),
    )
}
