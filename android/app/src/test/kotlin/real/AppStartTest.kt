package ph.fslquest.app.real

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.App
import ph.fslquest.app.AppContainer
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.Clock
import ph.fslquest.core.LessonId
import ph.fslquest.core.Rng
import ph.fslquest.data.FslDatabase
import ph.fslquest.data.TextKeys

/** The app's start through the container, and the typed routes that carry IDs only (F-039, F-076). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AppStartTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application = RuntimeEnvironment.getApplication()

    @Test
    fun theStartScreenIsHomeInTheContainersText() {
        val rng = object : Rng { override fun int(maxExclusive: Int) = 0 }
        val c = AppContainer(app, clock = Clock { "2026-12-06T09:00:00.000Z" }, rng = rng, opened = FslDatabase.open(app, "start-test.db"), online = flowOf(true))
        compose.setContent { App(c) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(c.text.t(TextKeys.s09_title)).fetchSemanticsNodes().isNotEmpty() }
    }

    private lateinit var controller: NavHostController
    private lateinit var nav: Nav
    private var finished = false

    /** A host with a stand-in lesson screen: the real one is registered by S2-15b. */
    private fun host() {
        compose.setContent {
            controller = rememberNavController()
            NavHost(controller, startDestination = HomeRoute) {
                composable<HomeRoute> {}
                composable<LessonRoute> {}
            }
        }
        compose.runOnIdle { nav = Nav(controller) { finished = true } }
    }

    @Test
    fun theLessonRouteKeepsItsId() {
        host()
        compose.runOnIdle { nav.lesson(LessonId("lesson-alphabet-1")) }
        compose.runOnIdle { assertEquals("lesson-alphabet-1", controller.currentBackStackEntry!!.toRoute<LessonRoute>().id) }
    }

    @Test
    fun backPopsOneEntryThenFinishes() {
        host()
        compose.runOnIdle { nav.lesson(LessonId("lesson-alphabet-1")); nav.back() }
        compose.runOnIdle {
            assertTrue(controller.currentBackStackEntry!!.destination.hasRoute(HomeRoute::class))
            assertFalse(finished)
            nav.back()
            assertTrue(finished)
        }
    }
}
