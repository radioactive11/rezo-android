package com.radioactive11.rezo.ui.shell

import androidx.compose.ui.test.junit4.StateRestorationTester
import com.radioactive11.rezo.testing.composeRule
import com.radioactive11.rezo.testing.withTestActivity
import com.radioactive11.rezo.ui.theme.RezoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The app frame on a (Robolectric) phone: Android's back button and gesture, and coming back after
// Android closed the app in the background.
@RunWith(RobolectricTestRunner::class)
class AppShellBackTest {
    private val compose = composeRule()

    @get:Rule
    val rules = compose.withTestActivity()

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun backClosesNowPlayingThenThePageThenGoesHome() {
        val navigator = Navigator()
        compose.setContent { RezoTheme { AppShell(navigator = navigator) } }
        compose.runOnUiThread {
            navigator.select(Tab.Library)
            navigator.open(Route.Album("a1"))
            navigator.openNowPlaying()
        }
        compose.waitForIdle()

        pressBack()
        assertFalse(navigator.isNowPlayingOpen)
        assertEquals(Route.Album("a1"), navigator.current)

        pressBack()
        assertEquals(Route.Library, navigator.current)

        pressBack()
        assertEquals(Tab.Home, navigator.tab)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun openPagesAndTheTabComeBackAfterAndroidClosesTheApp() {
        val restorer = StateRestorationTester(compose)
        lateinit var navigator: Navigator
        restorer.setContent {
            navigator = rememberNavigator()
            RezoTheme { AppShell(navigator = navigator) }
        }
        compose.runOnUiThread {
            navigator.open(Route.Genre("18", "Hip-Hop/Rap", "https://example.com/g.jpg"))
            navigator.select(Tab.Library)
            navigator.open(Route.Playlist("p1", "Late nights", edit = true))
            navigator.openNowPlaying()
        }
        compose.waitForIdle()

        restorer.emulateSavedInstanceStateRestore()

        assertEquals(Tab.Library, navigator.tab)
        assertEquals(listOf(Route.Library, Route.Playlist("p1", "Late nights", edit = true)), navigator.stack(Tab.Library))
        assertEquals(listOf(Route.Home, Route.Genre("18", "Hip-Hop/Rap", "https://example.com/g.jpg")), navigator.stack(Tab.Home))
        assertTrue(navigator.isNowPlayingOpen)
    }
}
