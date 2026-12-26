package ph.fslquest.app.real

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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
import ph.fslquest.app.features.session.CameraItems
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.ChallengeOutcome
import ph.fslquest.app.features.session.ChallengeView
import ph.fslquest.app.features.session.ChallengeViewModel
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.RowMark
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CameraEntry
import ph.fslquest.core.CameraState
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.QuizItem
import ph.fslquest.core.SignId
import ph.fslquest.core.TopicId
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Step
import ph.fslquest.core.rules.gateOpen
import ph.fslquest.data.Lang
import ph.fslquest.data.Opened
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.MissHint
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
    private val holders = mutableListOf<ViewModel>()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        main.end(holders)
        Dispatchers.resetMain()
    }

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
        ChallengeViewModel(c, ChallengeId(id), c.text.inLang(Lang.EN)).also { vm ->
            holders += vm
            settle { vm.view.value !is ChallengeView.Loading }
        }

    private inline fun <reified V : ChallengeView> ChallengeViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    private fun item(c: AppContainer, id: String): QuizItem = runBlocking { c.run.get(id) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
    private fun label(c: AppContainer, s: SignId) = c.content.signs.getValue(s).meaning.en

    /** Answers the item on screen, then Next. */
    private fun ChallengeViewModel.answer(c: AppContainer, right: Boolean, id: String = CH) {
        choose(c, right, id)
        tap { next() }
    }

    /** Answers the item on screen. A wrong Match board pairs each sign with the next sign's meaning. */
    private fun ChallengeViewModel.choose(c: AppContainer, right: Boolean, id: String = CH) {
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

    // S3-25a: the camera item (F-217, F-222; FR-34, FR-35, FR-45, FR-54), after the quiz and before the result

    private fun cameraContainer(content: Content, vararg script: CheckAnswer, fake: FakeChecker = FakeChecker(script.toList()), opened: Opened = memoryDb()) =
        testContainer(checker = { fake }, content = content, opened = opened) to fake

    /** One event, then the view of [V] it leads to. */
    private inline fun <reified V : ChallengeView> ChallengeViewModel.to(f: ChallengeViewModel.() -> Unit): V {
        f()
        settle { view.value is V }
        return at()
    }

    private fun threeCameraSigns() = cameralessContent().copy(camera = listOf(A, B, C).map { CameraEntry(it, CameraState.DRAFT) })

    /** Start, then every quiz item, [right] of them right: the screen after the last one. */
    private fun ChallengeViewModel.quiz(c: AppContainer, right: Int = 10) {
        val total = at<ChallengeView.Start>().state.items
        tap { begin() }
        for (i in 0 until total) answer(c, i < right)
    }

    /** The quiz passed: the permission screen of the camera item. */
    private fun toCamera(c: AppContainer) = started(c).apply {
        quiz(c)
        at<CameraView.Permission>()
    }

    /** Turns the camera on, then passes the first [signs] signs of the item; the last passed screen stays. */
    private fun ChallengeViewModel.pass(signs: Int) {
        to<CameraView.Ready> { cameraRun.allow() }
        repeat(signs) { i ->
            if (i > 0) to<CameraView.Ready> { cameraRun.next() }
            to<CameraView.Passed> { cameraRun.startTry() }
        }
    }

    private fun saved(c: AppContainer) = runBlocking { c.run.get(CH) }!!
    private fun best(c: AppContainer) = runBlocking { c.best.get(CH) }!!

    /** Every view the holder shows while [f] runs. */
    private fun ChallengeViewModel.shown(f: () -> Unit): List<ChallengeView> {
        val seen = mutableListOf<ChallengeView>()
        val watch = CoroutineScope(main)
        watch.launch { view.collect { seen += it } }
        main.scheduler.runCurrent()
        f()
        watch.cancel()
        return seen
    }

    @Test
    fun `the camera item shows after the last quiz item and before any result`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns())
        val vm = started(c)
        val seen = vm.shown { vm.quiz(c) }
        assertTrue("$seen", seen.none { it is ChallengeView.Result })
        assertTrue(vm.at<CameraView.Permission>().state.header.let { it.cameraOff && !it.noCamera })
        assertEquals(Phase.CAMERA to false, saved(c).state.phase to best(c).completed)
        assertEquals(0, fake.starts)
        // Closed between the two saves, at the settled result (F-188): it reopens at the camera item too.
        val row = saved(c)
        val gate = row.plan.gateAfter!!
        runBlocking { c.run.save(CH, row.copy(state = row.state.copy(phase = Phase.RESULT, index = gate))) }
        started(c).at<CameraView.Permission>()
        assertEquals(Phase.CAMERA, saved(c).state.phase)
    }

    @Test
    fun `after a passed camera item the result counts camera passed 1 and the best row is saved`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns(), Matched, Matched)
        val vm = toCamera(c)
        vm.pass(2)
        assertEquals(listOf(A, B), fake.asked)
        assertTrue(best(c).signCheckPassed) // saved with the answer, before the next screen
        val closed = saved(c)
        val seen = vm.shown { vm.to<ChallengeView.Result> { cameraRun.next() } }
        assertTrue("$seen", seen.none { it is ChallengeView.Loading })
        val result = vm.at<ChallengeView.Result>().state
        assertEquals(ChallengeOutcome.MASTERED to CameraItems(1, 0, 1), result.result to result.camera)
        assertEquals(true to true, best(c).let { it.completed to it.signCheckPassed })
        assertEquals(1 to 1, fake.starts to fake.stops)
        assertTrue(runBlocking { c.notes.all() }.filter { it.firstTryPass }.map { it.sign }.containsAll(listOf(A, B)))
        // Closed on the last passed screen, before its best row was saved: it reopens as done, with the row (F-234).
        val (c2) = cameraContainer(contentWithTwoCameraSigns())
        runBlocking { c2.run.save(CH, closed) }
        assertEquals(result.copy(opened = null), started(c2).at<ChallengeView.Result>().state.copy(opened = null))
        assertEquals(Phase.DONE to best(c), saved(c2).state.phase to best(c2))
    }

    @Test
    fun `a quiz under 60 percent shows the result with no camera item`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns())
        val vm = started(c)
        vm.quiz(c, right = 5)
        val result = vm.at<ChallengeView.Result>().state
        assertEquals(ChallengeOutcome.NOT_COMPLETED to CameraItems(0, 0, 1), result.result to result.camera)
        started(c).at<ChallengeView.Result>()
        assertEquals(0, fake.starts)
    }

    @Test
    fun `FR-45 Skip for now on the camera item gives a result with camera skipped 1 and the Challenge completed, not mastered`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns())
        val vm = toCamera(c)
        val result = vm.to<ChallengeView.Result> { cameraRun.skip() }.state
        assertEquals(ChallengeOutcome.COMPLETED to CameraItems(0, 1, 1), result.result to result.camera)
        assertEquals(true to false, best(c).let { it.completed to it.signCheckPassed })
        assertEquals(0, fake.starts)
        assertEquals(result, started(c).at<ChallengeView.Result>().state) // the done run reopens at its result
    }

    @Test
    fun `FR-34 a 3 sign camera item passes only when every sign passes`() {
        val (c) = cameraContainer(threeCameraSigns(), Matched, Matched, Matched)
        val vm = toCamera(c)
        vm.pass(2)
        val ready = vm.to<CameraView.Ready> { cameraRun.next() }.state
        assertEquals(listOf(RowMark.PASSED, RowMark.PASSED, RowMark.NOW), ready.row!!.map { it.mark })
        assertEquals(false to false, best(c).let { it.completed to it.signCheckPassed })
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        assertEquals(CameraItems(1, 0, 1), vm.to<ChallengeView.Result> { cameraRun.next() }.state.camera)
        assertTrue(best(c).signCheckPassed)
    }

    @Test
    fun `FR-34 Skip for now on sign 2 of 3 skips the whole item`() {
        val (c) = cameraContainer(threeCameraSigns(), Matched)
        val vm = toCamera(c)
        vm.pass(1)
        vm.to<CameraView.Ready> { cameraRun.next() }
        val result = vm.to<ChallengeView.Result> { cameraRun.skip() }.state
        assertEquals(ChallengeOutcome.COMPLETED to CameraItems(0, 1, 1), result.result to result.camera)
        assertFalse(best(c).signCheckPassed)
    }

    @Test
    fun `a resumed run at the camera item shows the permission screen with the camera off`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns(), Matched, Matched)
        toCamera(c).apply { pass(1) }.close(Nav(host()) {})
        val again = started(c)
        assertTrue(again.at<CameraView.Permission>().state.header.cameraOff)
        assertEquals(1 to false, fake.starts to again.cameraRun.cameraOn)
        // The item starts again at sign-a: its second pass is not sign-b's, so a skip now is still a skip (FR-34).
        again.pass(1)
        assertEquals(listOf(A, A), fake.asked)
        assertEquals(listOf(A), saved(c).state.answers.mapNotNull { it.sign })
        again.to<CameraView.Ready> { cameraRun.next() }
        assertEquals(CameraItems(0, 1, 1), again.to<ChallengeView.Result> { cameraRun.skip() }.state.camera)
    }

    @Test
    fun `FR-54 Close and onCleared on a camera screen stop the camera once`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns())
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        val controller = host()
        vm.close(Nav(controller) {})
        assertEquals(1, fake.stops)
        assertTrue(controller.currentBackStackEntry?.destination?.route?.contains("CourseRoute") == true)
        ViewModelStore().apply { put("challenge", vm) }.clear()
        assertEquals(1 to 1, fake.starts to fake.stops)
        val (c2, on) = cameraContainer(contentWithTwoCameraSigns())
        val cleared = toCamera(c2)
        cleared.to<CameraView.Ready> { cameraRun.allow() }
        ViewModelStore().apply { put("challenge", cleared) }.clear()
        assertEquals(1 to false, on.stops to cleared.cameraRun.cameraOn)
    }

    @Test
    fun `a resumed 3 sign camera item after 3 misses on sign 1 still shows the permission screen with the camera off`() {
        val (c, fake) = cameraContainer(threeCameraSigns(), *Array(3) { NotMatched(MissHint.MORE_LIGHT) })
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        repeat(3) { i ->
            vm.cameraRun.startTry()
            settle { vm.view.value is CameraView.Missed && saved(c).state.tries == i + 1 }
        }
        vm.close(Nav(host()) {})
        val again = started(c)
        assertTrue(again.at<CameraView.Permission>().state.header.cameraOff)
        assertEquals(1, fake.starts)
        val ready = again.to<CameraView.Ready> { cameraRun.allow() }.state
        assertEquals(A to Count(1, 3), ready.sign.id to ready.tries)
    }

    @Test
    fun `Try again asks for the camera permission again`() {
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns(), Matched, Matched)
        val vm = toCamera(c)
        vm.pass(2)
        vm.to<ChallengeView.Result> { cameraRun.next() }
        vm.tap { again() }
        vm.quiz(c)
        vm.at<CameraView.Permission>()
        assertEquals(1, fake.starts)
    }

    @Test
    fun `a stored row whose camera item has no sign starts over`() {
        val (c) = cameraContainer(contentWithTwoCameraSigns())
        toCamera(c)
        val row = saved(c)
        runBlocking { c.run.save(CH, row.copy(plan = row.plan.copy(steps = row.plan.steps.map { if (it is Step.Camera) Step.Camera(emptyList()) else it }))) }
        started(c).at<ChallengeView.Start>()
        // Nor is one used that is at its camera item with no quiz result: it could never show a result.
        runBlocking { c.run.save(CH, row.copy(state = row.state.copy(result = null))) }
        started(c).at<ChallengeView.Start>()
    }

    @Test
    fun `a failed save at the end of the camera item opens the item again`() {
        val opened = memoryDb()
        val (c, fake) = cameraContainer(contentWithTwoCameraSigns(), Matched, Matched, Matched, Matched, opened = opened)
        val vm = toCamera(c)
        vm.pass(2)
        // Room is not on this module's class path, so the statement goes in by reflection.
        fun Any.call(name: String): Any = javaClass.getMethod(name).invoke(this)!!
        fun sql(s: String) = (opened.db as Any).call("getOpenHelper").call("getWritableDatabase").let { it.javaClass.getMethod("execSQL", String::class.java).invoke(it, s) }
        sql("CREATE TRIGGER full BEFORE INSERT ON run BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        vm.to<CameraView.Permission> { cameraRun.next() } // the camera waits to be asked for again (FR-54)
        assertEquals(Phase.CAMERA to 1, saved(c).state.phase to fake.starts)
        sql("DROP TRIGGER full")
        vm.pass(2)
        assertEquals(CameraItems(1, 0, 1), vm.to<ChallengeView.Result> { cameraRun.next() }.state.camera)
    }

    @Test
    fun `closed while its end is saved it still gets its best row, after the quiz and after the camera item`() {
        for (camera in listOf(false, true)) {
            val clock = HoldingClock()
            val opened = memoryDb()
            val fake = FakeChecker(listOf(Matched, Matched))
            val content = if (camera) contentWithTwoCameraSigns() else cameralessContent()
            val c = testContainer(clock = clock, checker = { fake }, content = content, opened = opened)
            val vm = if (camera) toCamera(c).apply { pass(2) } else started(c).apply {
                tap { begin() }
                repeat(9) { answer(c, true) }
                choose(c, true)
            }
            if (camera) opened.sql("DELETE FROM best") // so the item's end has a best row to write
            clock.hold()
            if (camera) vm.cameraRun.next() else vm.next()
            settle { clock.held } // the run is saved; its best row is not
            ViewModelStore().apply { put("challenge", vm) }.clear()
            clock.release()
            settle { runBlocking { c.best.get(CH) }?.completed == true } // not only when it opens again
            assertEquals(camera, best(c).signCheckPassed)
        }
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
        val A = SignId("sign-a")
        val B = SignId("sign-b")
        val C = SignId("sign-c")
    }
}
