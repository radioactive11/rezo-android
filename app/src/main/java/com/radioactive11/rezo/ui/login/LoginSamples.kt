package com.radioactive11.rezo.ui.login

import com.radioactive11.rezo.data.auth.SocialProvider

// The login screen in each of its states, for previews and screenshot tests.
object LoginSamples {
    val signedOut = LoginState()

    // Google's sign-in page is open.
    val connectingGoogle = LoginState(connecting = SocialProvider.GOOGLE)

    // Google couldn't be reached.
    val noConnection = LoginState(problem = LoginProblem(LoginMessage.NO_CONNECTION, SocialProvider.GOOGLE))

    private const val EMAIL = "priya@example.com"

    // The email sheet, step 1, with an address typed in.
    val enterEmail = LoginState(emailSheet = EmailSheetState(email = EMAIL))

    // Step 2, two digits in, the resend timer running.
    val enterCode = LoginState(
        emailSheet = EmailSheetState(step = EmailStep.CODE, email = EMAIL, code = "48", resendSeconds = 24),
    )

    // Step 2 after a wrong code: the digits stay, and the timer has run out.
    val wrongCode = LoginState(
        emailSheet = EmailSheetState(
            step = EmailStep.CODE,
            email = EMAIL,
            code = "481902",
            problem = LoginProblem(LoginMessage.WRONG_CODE),
            wrongCodes = 1,
        ),
    )

    // Step 3.
    val signingIn = LoginState(emailSheet = EmailSheetState(step = EmailStep.SIGNING_IN, email = EMAIL, code = "481920"))
}
