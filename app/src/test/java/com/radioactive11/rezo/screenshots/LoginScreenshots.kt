package com.radioactive11.rezo.screenshots

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.github.takahirom.roborazzi.DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.radioactive11.rezo.ui.components.PreviewArtwork
import com.radioactive11.rezo.ui.login.EmailSheetActions
import com.radioactive11.rezo.ui.login.FeaturedRecord
import com.radioactive11.rezo.ui.login.LoginContent
import com.radioactive11.rezo.ui.login.LoginSamples
import com.radioactive11.rezo.ui.login.LoginState
import com.radioactive11.rezo.ui.login.rememberCoverFlowState
import com.radioactive11.rezo.ui.theme.RezoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The login screen: as it opens, while Google connects, after a failed sign-in, the email sheet's
// steps, and on a small phone and with large text. The sheet is a window of its own (Material's
// bottom sheet), so those captures take the whole screen rather than only the app's window.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoginScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun default() = screenshots.captureScreen("login_default") { Login(LoginSamples.signedOut) }

    @Test
    fun connectingGoogle() = screenshots.captureScreen("login_connecting_google") { Login(LoginSamples.connectingGoogle) }

    @Test
    fun noConnection() = screenshots.captureScreen("login_no_connection") { Login(LoginSamples.noConnection) }

    // Another album in the middle: its colour behind, its name below.
    @Test
    fun anotherAlbum() = screenshots.captureScreen("login_another_album") {
        Login(LoginSamples.signedOut, startAt = 10)
    }

    // An older, smaller phone: everything scales down to fit.
    @Test
    @Config(qualifiers = "w360dp-h640dp-normal-notlong-notround-any-xhdpi-keyshidden-nonav")
    fun smallPhone() = screenshots.captureScreen("login_small_phone") { Login(LoginSamples.signedOut) }

    // The largest text size: the buttons and legal line grow, the headline doesn't, and the page
    // scrolls if it has to.
    @Test
    @Config(fontScale = 2f)
    fun largeText() = screenshots.captureScreen("login_large_text") { Login(LoginSamples.noConnection) }

    @Test
    fun emailStep() = captureWithSheet("login_email_enter_email") { Login(LoginSamples.enterEmail) }

    @Test
    fun codeStep() = captureWithSheet("login_email_enter_code") { Login(LoginSamples.enterCode) }

    @Test
    fun wrongCode() = captureWithSheet("login_email_wrong_code") { Login(LoginSamples.wrongCode) }

    @Test
    fun signingIn() = captureWithSheet("login_email_signing_in") { Login(LoginSamples.signingIn) }

    // Like ScreenshotRule.captureScreen, but the picture includes other windows (the sheet).
    @OptIn(ExperimentalRoborazziApi::class)
    private fun captureWithSheet(name: String, content: @Composable () -> Unit) {
        val compose = screenshots.compose
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                RezoTheme {
                    PreviewArtwork {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        captureScreenRoboImage("$DEFAULT_ROBORAZZI_OUTPUT_DIR_PATH/$name.png")
    }
}

@Composable
private fun Login(state: LoginState, startAt: Int = 0) {
    LoginContent(
        state = state,
        onSignIn = {},
        onEmail = {},
        emailActions = EmailSheetActions(),
        flowState = rememberCoverFlowState(FeaturedRecord.all.size, startAt),
    )
}
