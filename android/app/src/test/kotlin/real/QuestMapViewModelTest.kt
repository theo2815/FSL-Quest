package ph.fslquest.app.real

import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.ChallengeRoute
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.FinalQuestRoute
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.SignCheckRoute
import ph.fslquest.app.features.home.QuestMapViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.real.HomeViewModelTest.Companion.L1
import ph.fslquest.app.real.HomeViewModelTest.Companion.STAR
import ph.fslquest.app.real.HomeViewModelTest.Companion.alphabetLessons
import ph.fslquest.core.CARDS
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Slots
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

/** The quest map (S2-22; F-021, F-067, F-084; FR-24, FR-25), the twin of the website's questmap.holder.test.ts. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class QuestMapViewModelTest {
    private val alphabet = CARDS[0]

    private fun map(c: AppContainer) = QuestMapViewModel(c, alphabet).also { runBlocking { assertTrue(it.load()) } }

    @Test
    fun `FR-25 a stop is locked until the stop before it is completed`() {
        val c = testContainer()
        assertEquals(StopStatus.LOCKED, map(c).state.value!!.stops[1].status)
        runBlocking { c.best.save(L1, STAR.copy(completed = false)) }
        assertEquals("a result that is not completed opens nothing", StopStatus.LOCKED, map(c).state.value!!.stops[1].status)
        runBlocking { c.best.save(L1, STAR) }
        assertEquals(StopStatus.NOT_STARTED, map(c).state.value!!.stops[1].status)
    }

    @Test
    fun `a locked stop says what opens it, with the name of the stop before it`() {
        val c = testContainer()
        val stops = map(c).state.value!!.stops
        assertNull("the first stop is open", stops[0].opens)
        assertEquals(c.text.t(TextKeys.s10_opens_after, Slots.name to stops[0].name), stops[1].opens)
        val challenge = stops.indexOfFirst { it.kind == StopKind.CHALLENGE }
        assertEquals(c.text.t(TextKeys.s10_opens_after, Slots.name to stops[challenge].name), stops[challenge + 1].opens)
        assertTrue(stops[challenge].name, stops[challenge].name.startsWith("Challenge · "))
        assertEquals(c.text.t(TextKeys.s10_opens_all), stops.last().opens)
    }

    @Test
    fun `every stop carries its content ID and its kind from the content`() {
        val c = testContainer()
        val stops = map(c).state.value!!.stops
        assertEquals(cardStops(c.content, alphabet).map { it.id to it.kind }, stops.map { it.id to it.kind })
        assertTrue(stops.any { it.kind == StopKind.CHALLENGE })
        assertEquals(StopKind.FINAL, stops.last().kind)
    }

    @Test
    fun `tapping a lesson stop opens LessonRoute with that ID, a Challenge stop ChallengeRoute, the Final Quest FinalQuestRoute`() {
        val c = testContainer()
        val lessons = alphabetLessons(c)
        // Every stop but the Final Quest completed, so the Challenges and the Final Quest are open and a tap reaches Nav.
        runBlocking { for (s in cardStops(c.content, alphabet).dropLast(1)) c.best.save(s.id, STAR) }
        val vm = map(c)
        assertEquals(StopStatus.NOT_STARTED, vm.state.value!!.stops.last().status)
        val controller = host()
        val nav = Nav(controller) {}
        vm.onOpenStop(nav, lessons[1])
        assertEquals(lessons[1], controller.currentBackStackEntry!!.toRoute<LessonRoute>().id)
        controller.popBackStack()
        val challenge = cardStops(c.content, alphabet).first { it.kind == StopKind.CHALLENGE }.id
        vm.onOpenStop(nav, challenge)
        assertEquals(challenge, controller.currentBackStackEntry!!.toRoute<ChallengeRoute>().id)
        controller.popBackStack()
        vm.onOpenStop(nav, cardStops(c.content, alphabet).last().id)
        assertEquals(cardStops(c.content, alphabet).last().id, controller.currentBackStackEntry!!.toRoute<FinalQuestRoute>().id)
    }

    @Test
    fun `FR-24 the five marks come from lessonStatus`() {
        val c = testContainer()
        val lessons = alphabetLessons(c)
        assertEquals(listOf(StopStatus.NOT_STARTED, StopStatus.LOCKED, StopStatus.LOCKED), map(c).state.value!!.stops.take(3).map { it.status })
        runBlocking {
            c.best.save(lessons[0], STAR) // completed with the quiz passed and no camera sign: Mastered
            c.best.save(lessons[1], STAR.copy(quizPassed = false))
            c.best.save(lessons[2], Best(quiz = 1, stars = 0, points = 10, completed = false, quizPassed = false, signCheckPassed = false))
        }
        assertEquals(
            listOf(StopStatus.MASTERED, StopStatus.COMPLETED, StopStatus.IN_PROGRESS, StopStatus.LOCKED),
            map(c).state.value!!.stops.take(4).map { it.status },
        )
    }

    @Test
    fun `all four Final Quests passed_ the map has no next step`() {
        val c = testContainer()
        assertEquals(L1, map(c).state.value!!.next!!.id)
        runBlocking { for (card in CARDS) for (s in cardStops(c.content, card)) c.best.save(s.id, STAR) }
        val s = map(c).state.value!!
        assertNull(s.next)
        assertTrue(s.stops.none { it.next })
    }

    // Sign Check later (S3-26b; FR-134, F-198, F-228): sign-a, a sign of Lesson 1, is on the camera list.

    @Test
    fun `FR-134 a lesson with a passed quiz and no Sign Check carries signCheck true`() {
        val c = testContainer(content = contentWithCameraSign("sign-a"))
        runBlocking { c.best.save(L1, STAR) }
        val stops = map(c).state.value!!.stops
        assertEquals(StopStatus.COMPLETED, stops[0].status)
        assertEquals(listOf(L1), stops.filter { it.signCheck }.map { it.id })
    }

    @Test
    fun `a lesson with Sign Check passed no quiz pass or no camera sign carries signCheck false`() {
        fun offered(c: AppContainer, best: Best) = runBlocking { c.best.save(L1, best) }.let { map(c).state.value!!.stops.any { it.signCheck } }
        assertFalse("Sign Check passed", offered(testContainer(content = contentWithCameraSign("sign-a")), STAR.copy(signCheckPassed = true)))
        assertFalse("no quiz pass", offered(testContainer(content = contentWithCameraSign("sign-a")), STAR.copy(completed = false, quizPassed = false)))
        assertFalse("no camera sign", offered(testContainer(), STAR))
    }

    @Test
    fun `onSignCheckLater opens SignCheckRoute with that lesson id`() {
        val c = testContainer(content = contentWithCameraSign("sign-a"))
        runBlocking { c.best.save(L1, STAR) }
        val controller = host()
        map(c).onSignCheckLater(Nav(controller) {}, L1)
        assertEquals(SignCheckRoute(L1), controller.currentBackStackEntry!!.toRoute<SignCheckRoute>())
    }

    /** A controller at the alphabet map, with stand-in screens. */
    private fun host(): NavHostController = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(CourseRoute("alphabet")) {
            composable<CourseRoute> {}
            composable<LessonRoute> {}
            composable<ChallengeRoute> {}
            composable<FinalQuestRoute> {}
            composable<SignCheckRoute> {}
        }
    }
}
