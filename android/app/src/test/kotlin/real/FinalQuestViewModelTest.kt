package ph.fslquest.app.real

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
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.FinalQuestRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.features.session.FinalQuestView
import ph.fslquest.app.features.session.FinalQuestViewModel
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CardId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.QuizItem
import ph.fslquest.core.QuizKind
import ph.fslquest.core.SignId
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.engine.Step
import ph.fslquest.core.finalQuestPassed
import ph.fslquest.core.rules.Best
import ph.fslquest.core.stopUnlocked
import ph.fslquest.data.Lang
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MatchSide

/**
 * The Final Quest state holder (S2-24; F-012, F-022, F-083; FR-31, FR-36 to FR-38, FR-56, FR-58, FR-63, NFR-40) over the
 * real content, the real numbers and a database in memory: the twin of the website's finalquest.holder.test.ts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class FinalQuestViewModelTest {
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

    private fun FinalQuestViewModel.tap(f: FinalQuestViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    private fun started(c: AppContainer, id: String = FQ) =
        FinalQuestViewModel(c, FinalQuestId(id), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is FinalQuestView.Loading } }

    private inline fun <reified V : FinalQuestView> FinalQuestViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    private fun item(c: AppContainer, id: String): QuizItem = runBlocking { c.run.get(id) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
    private fun label(c: AppContainer, s: SignId) = c.content.signs.getValue(s).meaning.en

    /** Answers the item on screen, then Next. A wrong Match board pairs each sign with the next sign's meaning. */
    private fun FinalQuestViewModel.answer(c: AppContainer, right: Boolean, id: String) {
        val q = item(c, id)
        val v = view.value
        if (v is FinalQuestView.WatchPick) {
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

    /** Start, then [right] items answered right and the rest wrong (all right when null): the result shows. */
    private fun FinalQuestViewModel.play(c: AppContainer, right: Int? = null, id: String = FQ): FinalQuestView.Result {
        val total = at<FinalQuestView.Start>().state.items
        tap { begin() }
        for (i in 0 until total) answer(c, i < (right ?: total), id)
        return at()
    }

    @Test
    fun `FR-36 it is locked until the last Challenge of the card is completed`() {
        val c = testContainer()
        val stops = cardStops(c.content, CardId("alphabet"))
        val lastChallenge = stops.last { it.kind == StopKind.CHALLENGE }
        val before = stops.dropLast(1).filter { it != lastChallenge }.associate { it.id to PASSED }
        assertFalse(stopUnlocked(FQ, before, c.content, c.numbers))
        assertTrue(stopUnlocked(FQ, before + (lastChallenge.id to PASSED), c.content, c.numbers))
    }

    @Test
    fun `FR-37 79% is not passed and 80% is passed`() {
        assertFalse(finalQuestPassed(79, 100, testContainer().numbers))
        val c = testContainer()
        val start = started(c).at<FinalQuestView.Start>().state
        assertEquals(listOf(20, 16), listOf(start.items, start.pass))
        assertEquals(Run.FINAL to true, start.header.run to start.header.noCamera)
        val pass = started(c).play(c, 16).state
        assertEquals(true to 16, pass.passed to pass.items.n)
        assertTrue(runBlocking { c.best.get(FQ) }!!.completed)
        val c2 = testContainer()
        val fail = started(c2).play(c2, 15).state
        assertEquals(listOf(false, 15, 16), listOf(fail.passed, fail.items.n, fail.need))
        assertFalse(runBlocking { c2.best.get(FQ) }!!.completed)
    }

    @Test
    fun `a pass saves the date of the first pass and does not move it on a later pass`() {
        val clock = FakeClock(T1)
        val c = testContainer(clock = clock)
        val vm = started(c)
        vm.play(c)
        assertEquals(T1, runBlocking { c.best.get(FQ) }!!.passedAt)
        clock.at = T2
        vm.tap { again() }
        vm.play(c)
        assertEquals(T1, runBlocking { c.best.get(FQ) }!!.passedAt)
    }

    @Test
    fun `passing the last Final Quest earns two badges and both are named`() {
        val c = testContainer()
        runBlocking {
            for (id in listOf("final-alphabet", "final-everyday", "final-school")) c.best.save(id, PASSED)
            c.badges.add("alpha", "2026-12-01T09:00:00.000Z")
        }
        val result = started(c, HEALTH).play(c, id = HEALTH).state
        assertTrue(result.passed)
        assertEquals(listOf("Healthcare Helper", "Quest Complete"), result.badges.map { it.name })
        assertEquals(listOf("alpha", "health", "quest"), runBlocking { c.badges.all() }.map { it.id }.sorted())
    }

    @Test
    fun `a guest's result says the certificate needs an account and has no sign-up button`() {
        val c = testContainer()
        val vm = started(c)
        val start = vm.at<FinalQuestView.Start>().state
        assertEquals(true to false, start.guest to start.accounts) // accounts false: the start screen draws no sign-up button
        assertEquals(TextKeys.course_alphabet, start.card)
        val result = vm.play(c).state
        assertTrue(result.guest)
        assertEquals(listOf("Alphabet Master"), result.badges.map { it.name })
        val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(CourseRoute("alphabet")) {
                composable<CourseRoute> {}
                composable<FinalQuestRoute> {}
                composable<CertificateRoute> {}
            }
            navigate(FinalQuestRoute(FQ))
        }
        vm.onCertificate(Nav(controller) {})
        settle { controller.currentBackStackEntry?.destination?.route?.contains("CertificateRoute") == true }
        assertEquals("alphabet", controller.currentBackStackEntry!!.toRoute<CertificateRoute>().card)
    }

    @Test
    fun `a worse replay never lowers points, stars or badges`() {
        val c = testContainer()
        val vm = started(c)
        vm.play(c)
        val best = runBlocking { c.best.get(FQ) }
        val badges = runBlocking { c.badges.all() }
        vm.tap { again() }
        vm.play(c, 16)
        assertEquals(best, runBlocking { c.best.get(FQ) })
        assertEquals(badges, runBlocking { c.badges.all() })
    }

    @Test
    fun `FR-128 a Match board counts as one item`() {
        val c = testContainer()
        val vm = started(c)
        vm.tap { begin() }
        val plan = runBlocking { c.run.get(FQ) }!!.plan
        assertTrue(plan.steps.any { it is Step.Quiz && it.item.kind == QuizKind.MATCH })
        assertEquals(20, plan.steps.size)
        val total = when (val v = vm.view.value) {
            is FinalQuestView.WatchPick -> v.state.count.total
            is FinalQuestView.Match -> v.state.count.total
            else -> error("no item on screen: $v")
        }
        assertEquals(20, total)
    }

    @Test
    fun `the result adds points once and a replay adds none`() {
        val c = testContainer()
        val vm = started(c)
        assertEquals(180, vm.play(c, 18).state.points)
        vm.tap { again() }
        val replay = vm.play(c, 18).state
        assertNull(replay.points)
        assertEquals(emptyList<String>(), replay.badges.map { it.name })
        assertEquals(180, runBlocking { c.best.get(FQ) }!!.points)
    }

    @Test
    fun `a stored run of an old version is dropped`() {
        val c = testContainer()
        val vm = started(c)
        vm.tap { begin() }
        repeat(3) { vm.answer(c, true, FQ) }
        val row = runBlocking { c.run.get(FQ) }!!
        runBlocking { c.run.save(FQ, row.copy(state = row.state.copy(v = 2))) } // as an older app version left it
        val again = started(c)
        again.tap { begin() }
        val n = when (val v = again.view.value) {
            is FinalQuestView.WatchPick -> v.state.count.n
            is FinalQuestView.Match -> v.state.count.n
            else -> error("no item on screen: $v")
        }
        assertEquals(1, n)
        assertEquals(0, runBlocking { c.run.get(FQ) }!!.state.answers.size) // the new run, saved over the old row
    }

    private companion object {
        const val FQ = "final-alphabet"
        const val HEALTH = "final-health"
        const val T1 = "2026-12-05T09:00:00.000Z"
        const val T2 = "2026-12-06T09:00:00.000Z"
        val PASSED = Best(quiz = 16, stars = 2, points = 160, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-01T09:00:00.000Z")
    }
}
