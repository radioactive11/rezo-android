package com.radioactive11.rezo.data.auth

import android.content.Context
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.network.serialization.errorMessage
import com.clerk.api.user.User
import com.radioactive11.rezo.AppConfig
import com.radioactive11.rezo.data.api.ApiError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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

// Who's signed in, on top of Clerk (the same Clerk instance as rezonance.in and the iPhone app).
// Signing in itself is Clerk's own login screen (ui/login/LoginScreen.kt). Clerk keeps the session
// on the phone, so a returning user goes straight in.
class Auth(scope: CoroutineScope) {
    // The signed-in person, or null when signed out (or before Clerk has loaded).
    val user: StateFlow<AppUser?> = Clerk.userFlow
        .map { it?.toAppUser() }
        .stateIn(scope, SharingStarted.Eagerly, Clerk.userFlow.value?.toAppUser())

    // False until Clerk has loaded its saved state: until then `user` isn't known yet, so show a
    // blank screen rather than the login screen.
    val isLoaded: StateFlow<Boolean> = Clerk.isInitialized

    // Signs out on this phone. AppGraph then stops the music and clears the library.
    suspend fun signOut() {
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

    companion object {
        // Starts Clerk. Called once, from RezoApplication.onCreate. Google and Discord send people
        // back to clerk://com.radioactive11.rezo.callback (Clerk's default), which has to be on the
        // Clerk instance's allowlist for mobile SSO redirects.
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
