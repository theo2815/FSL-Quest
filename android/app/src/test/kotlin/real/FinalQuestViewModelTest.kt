package ph.fslquest.app.real

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.FinalQuestRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.features.session.CameraOutcome
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.FinalQuestResultState
import ph.fslquest.app.features.session.FinalQuestView
import ph.fslquest.app.features.session.FinalQuestViewModel
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.features.session.afterOutcome
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CameraEntry
import ph.fslquest.core.CameraState
import ph.fslquest.core.CardId
import ph.fslquest.core.Content
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.QuizItem
import ph.fslquest.core.QuizKind
import ph.fslquest.core.SignId
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.engine.AnswerMark
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.bestOf
import ph.fslquest.core.finalQuestPassed
import ph.fslquest.core.rules.Best
import ph.fslquest.core.stopUnlocked
import ph.fslquest.data.Lang
import ph.fslquest.data.Opened
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.MissHint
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

    private fun FinalQuestViewModel.tap(f: FinalQuestViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    private fun started(c: AppContainer, id: String = FQ) =
        FinalQuestViewModel(c, FinalQuestId(id), c.text.inLang(Lang.EN)).also { vm ->
            holders += vm
            settle { vm.view.value !is FinalQuestView.Loading }
        }

    private inline fun <reified V : FinalQuestView> FinalQuestViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    private fun item(c: AppContainer, id: String): QuizItem = runBlocking { c.run.get(id) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
    private fun label(c: AppContainer, s: SignId) = c.content.signs.getValue(s).meaning.en

    /** Answers the item on screen, then Next. */
    private fun FinalQuestViewModel.answer(c: AppContainer, right: Boolean, id: String) {
        choose(c, right, id)
        tap { next() }
    }

    /** Answers the item on screen. A wrong Match board pairs each sign with the next sign's meaning. */
    private fun FinalQuestViewModel.choose(c: AppContainer, right: Boolean, id: String) {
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
        val controller = host()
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

    // S3-25a: the camera items (F-217, F-222, F-273, F-423; FR-37, FR-38, FR-44, FR-54, FR-128), after the quiz and before the result

    private fun cameraContainer(content: Content, vararg script: CheckAnswer, fake: FakeChecker = FakeChecker(script.toList()), opened: Opened = memoryDb()) =
        testContainer(checker = { fake }, content = content, opened = opened) to fake

    /** One event, then the view of [V] it leads to. */
    private inline fun <reified V : FinalQuestView> FinalQuestViewModel.to(f: FinalQuestViewModel.() -> Unit): V {
        f()
        settle { view.value is V }
        return at()
    }

    private fun fiveCameraSigns() = cameralessContent().copy(camera = ('a'..'e').map { CameraEntry(SignId("sign-$it"), CameraState.DRAFT) })

    /** Start, then every quiz item, [right] of them right: the first camera screen. */
    private fun toCamera(c: AppContainer, right: Int = 19) = started(c).apply { quiz(c, right) }

    private fun FinalQuestViewModel.quiz(c: AppContainer, right: Int) {
        tap { begin() }
        repeat(saved(c).plan.steps.count { it is Step.Quiz }) { answer(c, it < right, FQ) }
        at<CameraView.Permission>()
    }

    /** Turns the camera on and passes [items] camera items, up to the result. */
    private fun FinalQuestViewModel.passAll(items: Int): FinalQuestView.Result {
        to<CameraView.Ready> { cameraRun.allow() }
        repeat(items) { i ->
            to<CameraView.Passed> { cameraRun.startTry() }
            if (i < items - 1) to<CameraView.Ready> { cameraRun.next() }
        }
        return to<FinalQuestView.Result> { cameraRun.next() }
    }

    /** Skips every camera item, up to the result; a tap while a skip is being saved is dropped. */
    private fun FinalQuestViewModel.skipAll(): FinalQuestView.Result {
        settle {
            cameraRun.skip()
            view.value is FinalQuestView.Result
        }
        return at()
    }

    /** Turns the camera on and misses the item's 3 tries. */
    private fun FinalQuestViewModel.missItem(): CameraView.ItemNotPassed {
        to<CameraView.Ready> { cameraRun.allow() }
        for (next in listOf(2, 3)) {
            cameraRun.startTry()
            settle { (view.value as? CameraView.Missed)?.state?.miss?.tries == Count(next, 3) }
        }
        return to<CameraView.ItemNotPassed> { cameraRun.startTry() }
    }

    private fun saved(c: AppContainer) = runBlocking { c.run.get(FQ) }!!
    private fun best(c: AppContainer) = runBlocking { c.best.get(FQ) }!!
    private val miss = NotMatched(MissHint.MORE_LIGHT)

    /** Every view the holder shows while [f] runs. */
    private fun FinalQuestViewModel.shown(f: () -> Unit): List<FinalQuestView> {
        val seen = mutableListOf<FinalQuestView>()
        val watch = CoroutineScope(main)
        watch.launch { view.collect { seen += it } }
        main.scheduler.runCurrent()
        f()
        watch.cancel()
        return seen
    }

    @Test
    fun `the camera item shows after the last quiz item and before any result`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"))
        val vm = started(c)
        assertEquals(20, vm.at<FinalQuestView.Start>().state.items)
        val seen = vm.shown { vm.quiz(c, 19) }
        assertTrue("$seen", seen.none { it is FinalQuestView.Result })
        assertTrue(vm.at<CameraView.Permission>().state.header.let { it.cameraOff && !it.noCamera })
        assertEquals(Phase.CAMERA to 0, saved(c).state.phase to fake.starts)
    }

    @Test
    fun `a camera pass counts as a right item in the result`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"), Matched)
        val result = toCamera(c, 15).passAll(1).state
        assertEquals(true to Count(16, 20), result.passed to result.items)
        assertNull(result.skipped)
        assertEquals(listOf("First Sign", "Alphabet Master"), result.badges.map { it.name })
        assertEquals(1 to 1, fake.starts to fake.stops)
    }

    @Test
    fun `FR-38 Skip for now counts the camera item as not passed`() {
        val (c) = cameraContainer(contentWithCameraSign("sign-a"))
        val result = toCamera(c, 15).skipAll().state
        assertEquals(Triple(false, Count(15, 20), 1), Triple(result.passed, result.items, result.skipped))
        assertFalse(best(c).completed)
        assertEquals(emptyList<String>(), runBlocking { c.badges.all() }.map { it.id })
    }

    @Test
    fun `FR-44 three misses show the item not passed screen and then the result`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"), miss, miss, miss)
        val vm = toCamera(c)
        assertEquals("Letter A", vm.missItem().state.sign.word)
        assertEquals(1, fake.stops)
        // Closed on that screen: the run is done, and it reopens at its result with its badge (F-188).
        assertEquals(listOf("Alphabet Master"), started(c).at<FinalQuestView.Result>().state.badges.map { it.name })
        val result = vm.to<FinalQuestView.Result> { cameraRun.next() }.state
        assertEquals(Triple(true, Count(19, 20), null), Triple(result.passed, result.items, result.skipped))
        assertEquals(result.copy(badges = emptyList()), started(c).at<FinalQuestView.Result>().state.copy(badges = emptyList()))
    }

    @Test
    fun `F-273 a Final Quest with every camera item skipped can still be finished`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"))
        val result = toCamera(c, 16).skipAll().state
        assertEquals(Triple(true, Count(16, 20), 1), Triple(result.passed, result.items, result.skipped))
        assertEquals(Phase.DONE to 0, saved(c).state.phase to fake.starts)
        assertTrue(best(c).completed)
    }

    @Test
    fun `FR-54 Close and onCleared on a camera screen stop the camera once`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"))
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        val controller = host()
        vm.close(Nav(controller) {})
        assertEquals(1, fake.stops)
        assertTrue(controller.currentBackStackEntry?.destination?.route?.contains("CourseRoute") == true)
        ViewModelStore().apply { put("final", vm) }.clear()
        assertEquals(1 to 1, fake.starts to fake.stops)
        val (c2, on) = cameraContainer(contentWithCameraSign("sign-a"))
        val cleared = toCamera(c2)
        cleared.to<CameraView.Ready> { cameraRun.allow() }
        ViewModelStore().apply { put("final", cleared) }.clear()
        assertEquals(1 to false, on.stops to cleared.cameraRun.cameraOn)
        // Left as the next item is on its way: its camera must not start.
        val (c3, late) = cameraContainer(fiveCameraSigns(), Matched)
        val left = toCamera(c3, 15)
        left.to<CameraView.Ready> { cameraRun.allow() }
        left.to<CameraView.Passed> { cameraRun.startTry() }
        left.cameraRun.next()
        left.close(Nav(host()) {})
        settle { saved(c3).state.index == 16 }
        main.scheduler.advanceUntilIdle()
        assertEquals(1 to 1, late.starts to late.stops)
    }

    @Test
    fun `FR-38 the Final Quest ViewModel result passed agrees with the engine best completed`() {
        fun check(items: Int, passed: Boolean, vararg script: CheckAnswer, camera: FinalQuestViewModel.() -> FinalQuestView.Result) {
            val (c) = cameraContainer(contentWithCameraSign("sign-a"), *script)
            val result = toCamera(c, 15).camera().state
            assertEquals(Count(items, 20) to passed, result.items to result.passed)
            assertEquals(result.passed, saved(c).let { bestOf(it.plan, it.state, c.numbers) }.completed)
            assertEquals(result.passed, best(c).completed)
        }
        check(16, true, Matched) { passAll(1) }
        check(15, false) { skipAll() }
        check(15, false, miss, miss, miss) {
            missItem()
            to<FinalQuestView.Result> { cameraRun.next() }
        }
    }

    @Test
    fun `Try again asks for the camera permission again`() {
        val (c, fake) = cameraContainer(contentWithCameraSign("sign-a"), Matched)
        val vm = toCamera(c)
        vm.passAll(1)
        vm.tap { again() }
        vm.quiz(c, 19)
        assertEquals(1, fake.starts)
    }

    @Test
    fun `a run closed after its last sign passed reopens as done with its best row saved`() {
        val (c) = cameraContainer(contentWithCameraSign("sign-a"), Matched)
        val vm = toCamera(c, 15)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        vm.close(Nav(host()) {})
        assertEquals(Phase.CAMERA, saved(c).state.phase)
        // The app died before the best row was saved: a fresh database holds only the run.
        val (c2, fake) = cameraContainer(contentWithCameraSign("sign-a"))
        runBlocking { c2.run.save(FQ, saved(c)) }
        for (open in 1..2) { // reopened as done, and once more from the saved done run: its badges are named both times (F-188)
            val result = started(c2).at<FinalQuestView.Result>().state
            assertEquals(true to Count(16, 20), result.passed to result.items)
            assertEquals(listOf("First Sign", "Alphabet Master"), result.badges.map { it.name })
            assertEquals(Phase.DONE, saved(c2).state.phase)
        }
        assertEquals(true to true, best(c2).let { it.completed to it.signCheckPassed })
        assertEquals(0, fake.starts)
    }

    @Test
    fun `the item not passed screen counts the item that was missed`() {
        val (c) = cameraContainer(contentWithTwoCameraSigns(), miss, miss, miss)
        val vm = toCamera(c, 18)
        val missed = vm.missItem().state
        assertEquals(Count(1, 2), missed.count)
        // The run is at item 2 now: a late pass of the missed sign is never credited to it (FR-38).
        val (plan, state) = saved(c)
        assertEquals(state, afterOutcome(plan, state, CameraOutcome.Passed(missed.sign.id, 1), NOW))
        assertEquals(Count(2, 2), vm.to<CameraView.Ready> { cameraRun.next() }.state.count)
    }

    @Test
    fun `FR-38 FR-128 a 15 plus 5 Final Quest fails when all 5 camera items are skipped`() {
        val (c) = cameraContainer(fiveCameraSigns())
        val vm = toCamera(c, 15)
        assertEquals(15 to 5, saved(c).plan.steps.let { s -> s.count { it is Step.Quiz } to s.count { it is Step.Camera } })
        val result = vm.skipAll().state
        assertEquals(Triple(false, Count(15, 20), 5), Triple(result.passed, result.items, result.skipped))
        assertFalse(best(c).completed)
    }

    @Test
    fun `FR-38 FR-128 a 15 plus 5 Final Quest passes with 11 of 15 quiz and 5 of 5 camera`() {
        val (c, fake) = cameraContainer(fiveCameraSigns(), *Array(5) { Matched })
        val result = toCamera(c, 11).passAll(5).state
        assertEquals(true to Count(16, 20), result.passed to result.items)
        assertEquals(true to true, best(c).let { it.completed to it.signCheckPassed })
        assertTrue("Alphabet Master" in result.badges.map { it.name })
        assertEquals(5, fake.asked.distinct().size)
    }

    @Test
    fun `FR-44 FR-45 Skip for now tapped while a third miss is being saved leaves the next sign to be asked`() {
        val clock = HoldingClock()
        val opened = memoryDb()
        val c = testContainer(clock = clock, checker = { FakeChecker(listOf(miss, miss, miss)) }, content = contentWithTwoCameraSigns(), opened = opened)
        val vm = toCamera(c, 18)
        val next = (saved(c).plan.steps[19] as Step.Camera).signs.single()
        vm.to<CameraView.Ready> { cameraRun.allow() }
        for (n in listOf(2, 3)) {
            vm.cameraRun.startTry()
            settle { (vm.view.value as? CameraView.Missed)?.state?.miss?.tries == Count(n, 3) }
        }
        opened.sql("DELETE FROM best") // so the third miss has a best row to write
        clock.hold()
        vm.cameraRun.startTry()
        settle { clock.held } // the run is saved at the next item; the best row waits
        vm.at<CameraView.Signing>()
        vm.cameraRun.skip()
        main.scheduler.advanceUntilIdle()
        clock.release()
        settle { vm.view.value is CameraView.Ready || vm.view.value is FinalQuestView.Result }
        assertEquals(next to Count(2, 2), vm.at<CameraView.Ready>().state.let { it.sign.id to it.count })
        val between = saved(c) // that skip saved no run: this is the one from between the two saves
        assertEquals(listOf(AnswerMark(18, right = false, notPassed = true)), between.state.answers.drop(18))
        // A skip of the sign on screen still counts, once.
        val result = vm.to<FinalQuestView.Result> { cameraRun.skip() }.state
        assertEquals(Count(18, 20) to 1, result.items to result.skipped)

        // Killed between the two saves: it reopens at the next sign.
        val (c2) = cameraContainer(contentWithTwoCameraSigns())
        runBlocking { c2.run.save(FQ, between) }
        val again = started(c2)
        assertEquals(next, again.to<CameraView.Ready> { cameraRun.allow() }.state.sign.id)
    }

    /** Next on the last camera item, its best row held back, and the screen drawn again: no result until its badges are saved. */
    private fun resultWaitsForBadges(right: Int, vararg script: CheckAnswer, camera: FinalQuestViewModel.() -> Unit): FinalQuestResultState {
        val clock = HoldingClock()
        val online = MutableStateFlow(true)
        val opened = memoryDb()
        val c = testContainer(clock = clock, online = online, checker = { FakeChecker(script.toList()) }, content = contentWithCameraSign("sign-a"), opened = opened)
        val vm = toCamera(c, right)
        vm.camera()
        opened.sql("DELETE FROM best") // so the item's end has a best row to write
        clock.hold()
        val early = vm.shown {
            vm.cameraRun.next()
            settle { clock.held } // the run is saved as done; its best row and its badges are not
            online.value = false
            main.scheduler.advanceUntilIdle()
        }
        clock.release()
        assertTrue("$early", early.none { it is FinalQuestView.Result || it is FinalQuestView.Loading })
        settle { vm.view.value is FinalQuestView.Result }
        return vm.at<FinalQuestView.Result>().state
    }

    @Test
    fun `FR-58 after a camera pass the result waits for its badges`() {
        val result = resultWaitsForBadges(15, Matched) {
            to<CameraView.Ready> { cameraRun.allow() }
            to<CameraView.Passed> { cameraRun.startTry() }
        }
        assertEquals(listOf("First Sign", "Alphabet Master"), result.badges.map { it.name })
    }

    @Test
    fun `FR-58 after an item not passed the result waits for its badges`() {
        assertEquals(listOf("Alphabet Master"), resultWaitsForBadges(17, miss, miss, miss) { missItem() }.badges.map { it.name })
    }

    @Test
    fun `FR-58 after the last quiz item the result waits for its badges`() {
        val clock = HoldingClock()
        val online = MutableStateFlow(true)
        val c = testContainer(clock = clock, online = online)
        val vm = started(c)
        vm.tap { begin() }
        repeat(19) { vm.answer(c, true, FQ) }
        vm.choose(c, true, FQ)
        clock.hold()
        val early = vm.shown {
            vm.next()
            settle { clock.held }
            online.value = false
            main.scheduler.advanceUntilIdle()
        }
        clock.release()
        assertTrue("$early", early.none { it is FinalQuestView.Result || it is FinalQuestView.Loading })
        settle { vm.view.value is FinalQuestView.Result }
        assertEquals(listOf("Alphabet Master"), vm.at<FinalQuestView.Result>().state.badges.map { it.name })
    }

    @Test
    fun `a badge that cannot be saved never holds the result back`() {
        val opened = memoryDb()
        val (c) = cameraContainer(contentWithCameraSign("sign-a"), Matched, opened = opened)
        val vm = toCamera(c, 15)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("CREATE TRIGGER full BEFORE INSERT ON badges BEGIN SELECT RAISE(ABORT, 'full'); END")
        val result = vm.to<FinalQuestView.Result> { cameraRun.next() }.state
        assertEquals(true to emptyList<String>(), result.passed to result.badges.map { it.name })
        assertTrue(best(c).completed)
        opened.sql("DROP TRIGGER full")
        assertEquals("Alphabet Master", started(c).at<FinalQuestView.Result>().state.badges.last().name) // earned as it reopens
    }

    /** Left while [clock] holds a best row: the holder is cleared, and what it had begun to save is saved to its end. */
    private fun FinalQuestViewModel.clearedWhileHeld(c: AppContainer, clock: HoldingClock, badge: String) {
        settle { clock.held }
        ViewModelStore().apply { put("final", this@clearedWhileHeld) }.clear()
        clock.release()
        settle { runBlocking { c.badges.all() }.any { it.id == badge } } // not only when it opens again
        assertTrue(best(c).completed)
    }

    @Test
    fun `FR-58 closed while its last camera item is saved it still gets its best row and its badges, and the result names them`() {
        val clock = HoldingClock()
        val opened = memoryDb()
        val fake = FakeChecker(listOf(Matched))
        val c = testContainer(clock = clock, checker = { fake }, content = contentWithCameraSign("sign-a"), opened = opened)
        val vm = toCamera(c, 15)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("DELETE FROM best") // so the item's end has a best row to write
        clock.hold()
        vm.cameraRun.next()
        vm.clearedWhileHeld(c, clock, "alpha")
        assertEquals(1 to 1, fake.starts to fake.stops)
        assertEquals("Alphabet Master", started(c).at<FinalQuestView.Result>().state.badges.last().name)
    }

    @Test
    fun `FR-58 closed while its quiz result is saved it still gets its best row and its badge, and the result names it`() {
        val clock = HoldingClock()
        val c = testContainer(clock = clock)
        val vm = started(c)
        vm.tap { begin() }
        repeat(19) { vm.answer(c, true, FQ) }
        vm.choose(c, true, FQ)
        clock.hold()
        vm.next()
        vm.clearedWhileHeld(c, clock, "alpha")
        assertEquals(listOf("Alphabet Master"), started(c).at<FinalQuestView.Result>().state.badges.map { it.name })
    }

    /** A controller at the alphabet map with the Final Quest open above it, with stand-in screens. */
    private fun host() = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(CourseRoute("alphabet")) {
            composable<CourseRoute> {}
            composable<FinalQuestRoute> {}
            composable<CertificateRoute> {}
        }
        navigate(FinalQuestRoute(FQ))
    }

    private companion object {
        const val FQ = "final-alphabet"
        const val HEALTH = "final-health"
        const val T1 = "2026-12-05T09:00:00.000Z"
        const val T2 = "2026-12-06T09:00:00.000Z"
        val PASSED = Best(quiz = 16, stars = 2, points = 160, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-01T09:00:00.000Z")
    }
}
