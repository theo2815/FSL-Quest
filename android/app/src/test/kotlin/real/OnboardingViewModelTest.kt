package ph.fslquest.app.real

import android.os.Looper
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlin.reflect.KClass
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.LanguageRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.WelcomeRoute
import ph.fslquest.app.features.onboarding.OnboardingViewModel
import ph.fslquest.app.features.onboarding.WelcomeScreen
import ph.fslquest.app.features.onboarding.onboardingGraph
import ph.fslquest.app.features.onboarding.startDestination
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.data.Lang
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.theme.FslTheme

/** First open (S2-20; F-027, F-077; FR-01, FR-15, FR-16), the twin of the website's onboarding.holder.test.ts. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class OnboardingViewModelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `FR-15 a fresh install starts at the language page`() {
        assertEquals(LanguageRoute, runBlocking { startDestination(testContainer()) })
    }

    @Test
    fun `picking a language stores it and goes on to Welcome`() {
        val c = testContainer()
        val controller = compose.host(c, LanguageRoute) { onboardingGraph(c, it); composable<HomeRoute> {} }
        compose.onNodeWithText(c.text.t(TextKeys.lang_fil)).performClick()
        compose.waitFor(controller, WelcomeRoute::class)
        assertEquals(Lang.FIL, c.text.lang)
        assertEquals("fil", runBlocking { c.settings.get() }?.lang)
    }

    @Test
    fun `FR-01 Start as a guest marks first open done`() {
        val c = testContainer()
        val controller = compose.host(c, LanguageRoute) { onboardingGraph(c, it); composable<HomeRoute> {} }
        compose.runOnIdle { controller.navigate(WelcomeRoute) }
        compose.onNodeWithText(c.text.t(TextKeys.s02_guest)).performClick()
        compose.waitFor(controller, HomeRoute::class)
        assertTrue(runBlocking { c.settings.get() }?.firstOpenDone == true)
        assertNull("Language and Welcome are off the back stack", controller.previousBackStackEntry)
    }

    @Test
    fun `the second start opens Home straight`() {
        runBlocking { OnboardingViewModel(testContainer()).startAsGuest() }
        assertEquals(HomeRoute, runBlocking { startDestination(testContainer()) })
    }

    @Test
    fun `Welcome with the doors hidden has no log in event`() {
        val c = testContainer()
        val state = OnboardingViewModel(c).state.value
        assertFalse(state.accounts)
        compose.setContent { FslTheme { WelcomeScreen(state, c.text, onStart = {}, onLogin = {}) } }
        compose.onNodeWithText(c.text.t(TextKeys.s02_guest)).assertExists()
        compose.onNodeWithText(c.text.t(TextKeys.btn_login)).assertDoesNotExist()
    }
}

/** A NavHost at [start] holding the graphs [graphs] adds, with the app's Nav; returns its controller once drawn. */
fun ComposeContentTestRule.host(c: AppContainer, start: Any, graphs: NavGraphBuilder.(Nav) -> Unit): NavHostController {
    lateinit var controller: NavHostController
    setContent {
        controller = rememberNavController()
        val nav = remember(controller) { Nav(controller) {} }
        FslTheme { NavHost(controller, start) { graphs(nav) } }
    }
    waitForIdle()
    return controller
}

/** Waits until the screen on top is [route], running what the taps posted to the main thread meanwhile. */
fun ComposeContentTestRule.waitFor(controller: NavHostController, route: KClass<*>) = waitUntil(5_000) {
    shadowOf(Looper.getMainLooper()).idle()
    controller.currentBackStackEntry?.destination?.hasRoute(route) == true
}
