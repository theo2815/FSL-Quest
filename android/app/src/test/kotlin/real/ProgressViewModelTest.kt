package ph.fslquest.app.real

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.ProgressRoute
import ph.fslquest.app.SettingsRoute
import ph.fslquest.app.features.home.QuestMapViewModel
import ph.fslquest.app.features.progress.CourseId
import ph.fslquest.app.features.progress.ProgressState
import ph.fslquest.app.features.progress.ProgressViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CardId
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.rules.Best
import ph.fslquest.ui.StopStatus

/**
 * Progress (S2-26; F-183; FR-56, FR-58, FR-65) over the real content, the real numbers and a database in memory: the
 * twin of the website's progress.holder.test.ts. Percent and course status come from core, as on the quest maps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class ProgressViewModelTest {
    private val alphabet = CardId("alphabet")
    private fun done(stars: Int = 2) = Best(quiz = 4, stars = stars, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)
    private fun stops(c: AppContainer) = cardStops(c.content, alphabet)
    private fun progress(c: AppContainer): ProgressState = ProgressViewModel(c).let { vm -> runBlocking { vm.load() }; vm.state.value!! }
    private fun ProgressState.alphabet() = done!!.courses.single { it.id == CourseId.ALPHABET }

    private fun tabs() = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(HomeRoute) {
            composable<HomeRoute> {}
            composable<PracticeRoute> {}
            composable<ProgressRoute> {}
            composable<SettingsRoute> {}
            composable<CertificateRoute> {}
        }
    }

    @Test
    fun `the percent of a course is its stops done over all its stops`() {
        val c = testContainer()
        runBlocking { c.best.save(stops(c)[0].id, done()) }
        assertEquals(100 / stops(c).size, progress(c).alphabet().percent)
    }

    @Test
    fun `a course is Completed only when its Final Quest is passed`() {
        val c = testContainer()
        val all = stops(c)
        runBlocking { for (s in all.filter { it.kind != StopKind.FINAL }) c.best.save(s.id, done()) }
        assertEquals(StopStatus.IN_PROGRESS, progress(c).alphabet().status)
        runBlocking { c.best.save(all.single { it.kind == StopKind.FINAL }.id, done()) }
        assertEquals(StopStatus.COMPLETED to 100, progress(c).alphabet().let { it.status to it.percent })
    }

    @Test
    fun `FR-65 Progress shows the same stars and the same percent as the quest map`() {
        val c = testContainer()
        val lessons = stops(c).filter { it.kind == StopKind.LESSON }
        runBlocking {
            c.best.save(lessons[0].id, done(stars = 3))
            c.best.save(lessons[1].id, done(stars = 1))
        }
        val map = QuestMapViewModel(c, alphabet).also { runBlocking { assertTrue(it.load()) } }.state.value!!.stops
        val doneOnMap = map.count { it.status == StopStatus.COMPLETED || it.status == StopStatus.MASTERED }
        val p = progress(c)
        assertEquals(doneOnMap * 100 / map.size, p.alphabet().percent)
        assertEquals(4, p.done!!.stars.n)
        assertEquals(80, p.done!!.points) // the best rows' points only (FR-56)
    }

    @Test
    fun `a fresh guest sees the empty Progress state`() {
        val p = progress(testContainer())
        assertNull(p.done)
        assertEquals("lesson-alphabet-1" to false, p.next!!.let { it.id to it.started })
    }

    @Test
    fun `a finished course links to its certificate`() {
        val c = testContainer()
        val controller = tabs()
        ProgressViewModel(c).onCertificate(Nav(controller) {}, CourseId.ALPHABET)
        val entry = controller.currentBackStackEntry!!
        assertTrue(entry.destination.hasRoute(CertificateRoute::class))
        assertEquals("alphabet", entry.toRoute<CertificateRoute>().card)
    }

    @Test
    fun `the Practice and Progress tabs open their routes through openTab`() {
        val controller = tabs()
        val nav = Nav(controller) {}
        fun stack() = controller.currentBackStack.value.map { it.destination }.filter { it !is NavGraph }
        nav.tab(PracticeRoute)
        assertTrue(stack().last().hasRoute(PracticeRoute::class))
        nav.tab(ProgressRoute)
        assertEquals("Home and one tab", 2, stack().size)
        assertTrue(stack().last().hasRoute(ProgressRoute::class))
    }
}
