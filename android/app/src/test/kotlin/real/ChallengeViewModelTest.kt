package ph.fslquest.app.real

import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.ChallengeRoute
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.features.session.ChallengeOutcome
import ph.fslquest.app.features.session.ChallengeView
import ph.fslquest.app.features.session.ChallengeViewModel
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.LessonId
import ph.fslquest.core.QuizItem
import ph.fslquest.core.SignId
import ph.fslquest.core.TopicId
import ph.fslquest.core.engine.Step
import ph.fslquest.core.rules.gateOpen
import ph.fslquest.data.Lang
import ph.fslquest.ui.MatchSide

/**
 * The Challenge state holder (S2-24; F-012, F-059, F-083; FR-31, FR-34, FR-35, FR-48, FR-128, NFR-40) over the real
 * content, the real numbers and a database in memory: the twin of the website's challenge.holder.test.ts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class ChallengeViewModelTest {
    private val main = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

    /** Runs the holder's work (Room answers on its own thread) until [done] holds. */
    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    private fun ChallengeViewModel.tap(f: ChallengeViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    private fun started(c: AppContainer, id: String = CH) =
        ChallengeViewModel(c, ChallengeId(id), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is ChallengeView.Loading } }

    private inline fun <reified V : ChallengeView> ChallengeViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    private fun item(c: AppContainer, id: String): QuizItem = runBlocking { c.run.get(id) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
    private fun label(c: AppContainer, s: SignId) = c.content.signs.getValue(s).meaning.en

    /** Answers the item on screen, then Next. A wrong Match board pairs each sign with the next sign's meaning. */
    private fun ChallengeViewModel.answer(c: AppContainer, right: Boolean, id: String = CH) {
        val q = item(c, id)
        val v = view.value
        if (v is ChallengeView.WatchPick) {
            tap { pick(v.state.options.indexOfFirst { (it.label == label(c, q.sign)) == right }) }
        } else {
            val meanings = q.options.sortedBy { it.v }
            for (s in q.options.indices) {
                tap { pick(MatchSide.SIGN, s) }
                tap { pick(MatchSide.MEANING, meanings.indexOf(if (right) q.options[s] else q.options[(s + 1) % q.options.size])) }
            }
        }
        tap { next() }
    }

    /** Start, then [right] items answered right and the rest wrong: the result shows. */
    private fun ChallengeViewModel.play(c: AppContainer, right: Int, id: String = CH): ChallengeView.Result {
        val total = at<ChallengeView.Start>().state.items
        tap { begin() }
        for (i in 0 until total) answer(c, i < right, id)
        return at()
    }

    private fun need(c: AppContainer, total: Int) = (0..total).first { gateOpen(it, total, c.numbers) }

    @Test
    fun `a Challenge with no camera items runs on quiz items alone`() {
        val c = testContainer()
        val vm = started(c)
        val start = vm.at<ChallengeView.Start>().state
        assertEquals(Run.CHALLENGE to true, start.header.run to start.header.noCamera)
        vm.tap { begin() }
        val plan = runBlocking { c.run.get(CH) }!!.plan
        assertTrue(plan.steps.all { it is Step.Quiz })
        assertEquals(start.items, plan.steps.size)
    }

    @Test
    fun `FR-35 60% of the quiz questions complete it and it is Mastered with no camera item`() {
        val c = testContainer()
        val vm = started(c)
        val total = vm.at<ChallengeView.Start>().state.items
        val result = vm.play(c, need(c, total)).state
        assertEquals(ChallengeOutcome.MASTERED, result.result)
        assertTrue(runBlocking { c.best.get(CH) }!!.completed)
    }

    @Test
    fun `under 60% it is not completed and says what completes it`() {
        val c = testContainer()
        val vm = started(c)
        val total = vm.at<ChallengeView.Start>().state.items
        val result = vm.play(c, need(c, total) - 1).state
        assertEquals(ChallengeOutcome.NOT_COMPLETED, result.result)
        assertEquals(need(c, total), result.need)
        assertFalse(runBlocking { c.best.get(CH) }!!.completed)
    }

    @Test
    fun `a worse replay keeps the best result and the best points`() {
        val c = testContainer()
        val vm = started(c)
        val total = vm.at<ChallengeView.Start>().state.items
        vm.play(c, total)
        val best = runBlocking { c.best.get(CH) }!!
        vm.tap { again() }
        val replay = vm.play(c, need(c, total)).state
        assertNull(replay.points)
        assertNull("a replay opened nothing new", replay.opened)
        assertEquals(best, runBlocking { c.best.get(CH) })
    }

    @Test
    fun `finishing it opens the next step`() {
        val c = testContainer()
        val vm = started(c)
        val result = vm.play(c, vm.at<ChallengeView.Start>().state.items).state
        val next = c.content.topics.getValue(TopicId("topic-alphabet-2")).lessons.first()
        assertEquals(c.content.lessons.getValue(next).name.en, result.opened)
        val controller = host()
        vm.onContinue(Nav(controller) {})
        settle { controller.currentBackStackEntry?.destination?.route?.contains("LessonRoute") == true }
        assertEquals(next.v, controller.currentBackStackEntry!!.toRoute<LessonRoute>().id)
        assertNull("the run is cleared", runBlocking { c.run.get(CH) })
    }

    @Test
    fun `a softer line at half or less right`() {
        val c = testContainer()
        val vm = started(c)
        val total = vm.at<ChallengeView.Start>().state.items
        assertTrue(vm.play(c, total / 2).state.close)
        vm.tap { again() }
        assertFalse(vm.play(c, total).state.close)
    }

    @Test
    fun `a sign may repeat when the topic is short`() {
        val real = cameralessContent()
        val topic = real.topics.getValue(TopicId("topic-alphabet-2"))
        val short = real.copy(topics = real.topics + (topic.id to topic.copy(lessons = listOf(LessonId("lesson-alphabet-5")))))
        assertEquals(3, short.lessons.getValue(LessonId("lesson-alphabet-5")).signs.size)
        val c = testContainer(content = short)
        val id = topic.challenge.id.v
        val vm = started(c, id)
        assertTrue(vm.at<ChallengeView.Start>().state.items >= c.numbers.quizSize.challenge.min)
        vm.tap { begin() }
        val asked = runBlocking { c.run.get(id) }!!.plan.steps.map { (it as Step.Quiz).item.sign }
        assertTrue(asked.size > asked.toSet().size)
    }

    @Test
    fun `an unknown ID shows the missing screen and writes nothing`() {
        val c = testContainer()
        val vm = started(c, "challenge-nope")
        vm.at<ChallengeView.Missing>()
        vm.begin()
        vm.next()
        main.scheduler.advanceUntilIdle()
        assertNull(runBlocking { c.run.get("challenge-nope") })
        assertEquals(emptyMap<String, Any>(), runBlocking { c.best.all() })
    }

    @Test
    fun `the run is saved after every answer and resumes at the same item`() {
        val c = testContainer()
        val vm = started(c)
        vm.tap { begin() }
        repeat(3) { vm.answer(c, true) }
        val saved = runBlocking { c.run.get(CH) }!!
        assertEquals(3 to 3, saved.state.index to saved.state.answers.size)
        val again = started(c) // a new holder on the same database: the app opened again
        val count = when (val v = again.view.value) {
            is ChallengeView.WatchPick -> v.state.count
            is ChallengeView.Match -> v.state.count
            else -> error("no item on screen: $v")
        }
        assertEquals(4, count.n)
        assertEquals(saved.plan, runBlocking { c.run.get(CH) }!!.plan)
    }

    /** A controller at the alphabet map with the Challenge open above it, with stand-in screens. */
    private fun host(): NavHostController = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(CourseRoute("alphabet")) {
            composable<CourseRoute> {}
            composable<ChallengeRoute> {}
            composable<LessonRoute> {}
        }
        navigate(ChallengeRoute(CH))
    }

    private companion object {
        const val CH = "challenge-alphabet-1"
    }
}
