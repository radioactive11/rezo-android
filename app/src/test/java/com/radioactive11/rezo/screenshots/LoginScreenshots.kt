package com.radioactive11.rezo.screenshots

import androidx.compose.runtime.Composable
import com.radioactive11.rezo.ui.login.FeaturedRecord
import com.radioactive11.rezo.ui.login.WelcomeContent
import com.radioactive11.rezo.ui.login.rememberCoverFlowState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The login screen's welcome: as it opens, with another album in the middle, on a small phone and
// with large text. (Clerk's own screens, which its buttons open, need Clerk running, so they're
// checked on a phone.)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoginScreenshots {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun default() = screenshots.captureScreen("login_default") { Welcome() }

    // Another album in the middle: its colour behind, its name below.
    @Test
    fun anotherAlbum() = screenshots.captureScreen("login_another_album") { Welcome(startAt = 10) }

    // An older, smaller phone: everything scales down to fit.
    @Test
    @Config(qualifiers = "w360dp-h640dp-normal-notlong-notround-any-xhdpi-keyshidden-nonav")
    fun smallPhone() = screenshots.captureScreen("login_small_phone") { Welcome() }

    // The largest text size: the buttons and legal line grow, the headline doesn't, and the page
    // scrolls if it has to.
    @Test
    @Config(fontScale = 2f)
    fun largeText() = screenshots.captureScreen("login_large_text") { Welcome() }
}

@Composable
private fun Welcome(startAt: Int = 0) {
    WelcomeContent(
        onGetStarted = {},
        onHaveAccount = {},
        flowState = rememberCoverFlowState(FeaturedRecord.all.size, startAt),
    )
}
