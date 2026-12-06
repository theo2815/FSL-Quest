package ph.fslquest.app.real

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.SettingsRoute
import ph.fslquest.app.openTab

// Two stand-ins for the Practice and Progress tabs, whose screens come with S2-26.
@Serializable internal data object PracticeTab
@Serializable internal data object ProgressTab

/** System Back between the four main tabs (S2-22, F-186): tabs never pile up, and Home is always under one. */
@RunWith(RobolectricTestRunner::class)
class TabBackTest {
    private val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(HomeRoute) {
            composable<HomeRoute> {}
            composable<SettingsRoute> {}
            composable<PracticeTab> {}
            composable<ProgressTab> {}
        }
    }

    private fun stack() = controller.currentBackStack.value.map { it.destination }.filter { it !is NavGraph }

    @Test
    fun `tabs do not pile up_ Home, Practice, Progress, Settings, Home leaves Home alone on the stack`() {
        for (tab in listOf(HomeRoute, PracticeTab, ProgressTab, SettingsRoute)) controller.openTab(tab)
        assertEquals("Home and one tab", 2, stack().size)
        controller.openTab(HomeRoute)
        assertEquals(1, stack().size)
        assertTrue(stack().single().hasRoute(HomeRoute::class))
    }

    @Test
    fun `Back from a tab returns to Home`() {
        controller.openTab(PracticeTab)
        controller.openTab(SettingsRoute)
        assertTrue(controller.popBackStack())
        assertTrue(controller.currentDestination!!.hasRoute(HomeRoute::class))
    }

    @Test
    fun `Back from Home leaves the app`() {
        var left = false
        val nav = Nav(controller) { left = true }
        controller.openTab(SettingsRoute)
        nav.back()
        assertFalse("Back from Settings is Home", left)
        nav.back()
        assertTrue(left)
    }
}
