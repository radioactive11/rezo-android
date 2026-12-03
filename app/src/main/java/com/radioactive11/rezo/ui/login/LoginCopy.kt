package com.radioactive11.rezo.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.auth.SocialProvider

// The words for a failed sign-in step.
@Composable
internal fun LoginProblem.text(): String = when (message) {
    LoginMessage.CANCELLED -> stringResource(R.string.login_error_cancelled)
    LoginMessage.NO_CONNECTION -> when (provider) {
        null -> stringResource(R.string.login_error_no_connection)
        else -> stringResource(R.string.login_error_no_connection_to, provider.displayName())
    }
    LoginMessage.WRONG_CODE -> stringResource(R.string.login_error_wrong_code)
    LoginMessage.CODE_EXPIRED -> stringResource(R.string.login_error_code_expired)
    LoginMessage.INVALID_EMAIL -> stringResource(R.string.login_error_invalid_email)
    LoginMessage.CODE_NOT_SENT -> stringResource(R.string.login_error_code_not_sent)
    LoginMessage.NOT_SIGNED_IN -> stringResource(R.string.login_error_not_signed_in)
}

@Composable
private fun SocialProvider.displayName(): String = when (this) {
    SocialProvider.GOOGLE -> stringResource(R.string.login_google)
    SocialProvider.DISCORD -> stringResource(R.string.login_discord)
}
