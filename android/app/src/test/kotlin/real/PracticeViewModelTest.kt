package ph.fslquest.app.real

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import java.io.File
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
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.PracticeRunRoute
import ph.fslquest.app.SignCheckRoute
import ph.fslquest.app.features.practice.PracticeViewModel
import ph.fslquest.app.features.practice.SignCheckItem
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.PracticeEnd
import ph.fslquest.app.features.session.PracticeRunView
import ph.fslquest.app.features.session.PracticeRunViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.Rng
import ph.fslquest.core.SignId
import ph.fslquest.core.SignNote
import ph.fslquest.core.mistakeSet
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Lang
import ph.fslquest.data.Opened
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.MissHint

/**
 * The Practice list and a practice set (S2-26; F-023, F-048, F-066, F-183, F-187; FR-66 to FR-69) over the real content,
 * the real numbers and a database in memory: the twin of the website's practice.holder.test.ts and
 * practicerun.holder.test.ts. With an Rng that gives 0, each question's right answer is its first option.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class PracticeViewModelTest {
    private val main = StandardTestDispatcher()
    private val holders = mutableListOf<ViewModel>()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        main.end(holders)
        Dispatchers.resetMain()
    }

    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    private val L1 = LessonId("lesson-alphabet-1")
    private val L2 = LessonId("lesson-alphabet-2")
    private val L3 = LessonId("lesson-alphabet-3")
    private val done = Best(quiz = 4, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)
    private fun signs(c: AppContainer, l: LessonId) = c.content.lessons.getValue(l).signs
    private fun missed(c: AppContainer) = runBlocking { mistakeSet(c.notes.all(), c.numbers) }
    private fun miss(c: AppContainer, sign: SignId) = runBlocking { c.notes.save(SignNote(sign, missed = true, missedAt = NOW, firstTryPass = false)) }

    private fun list(c: AppContainer) = PracticeViewModel(c).let { vm -> runBlocking { vm.load() }; vm.state.value!! }

    private fun run(c: AppContainer, kind: PracticeKind, lesson: LessonId? = null) =
        PracticeRunViewModel(c, kind, lesson, c.text.inLang(Lang.EN)).also { vm ->
            holders += vm
            settle { vm.view.value !is PracticeRunView.Loading }
        }

    private fun PracticeRunViewModel.tap(f: PracticeRunViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    /** Answers every question, right or wrong as [right] says for each, until the end. */
    private fun PracticeRunViewModel.play(right: (Int) -> Boolean): PracticeRunView.End {
        quiz(right)
        return view.value as PracticeRunView.End
    }

    private fun PracticeRunViewModel.quiz(right: (Int) -> Boolean) {
        var i = 0
        while (true) {
            val v = view.value as? PracticeRunView.WatchPick ?: break
            tap { pick(if (right(i)) 0 else 1) }
            assertEquals(right(i), (view.value as PracticeRunView.WatchPick).state.result?.right)
            tap { next() }
            i++
        }
    }

    /** Gives [first] in order, then 0: a shuffle's picks, then each question's right answer first. */
    private fun firstThen(vararg first: Int) = object : Rng {
        private val left = ArrayDeque(first.toList())
        override fun int(maxExclusive: Int) = (left.removeFirstOrNull() ?: 0) % maxExclusive
    }

    @Test
    fun `an unlocked lesson with no stars is listed and says not played`() {
        val c = testContainer()
        val s = list(c)
        assertEquals(listOf(L1), s.lessons.map { it.id })
        assertNull(s.lessons.single().stars)
        assertTrue(s.someLocked)
    }

    @Test
    fun `FR-66 a locked lesson is not listed`() {
        val c = testContainer()
        runBlocking { c.best.save(L1.v, done) }
        val s = list(c)
        assertEquals(listOf(L1, L2), s.lessons.map { it.id })
        assertEquals(listOf(2, null), s.lessons.map { it.stars })
        assertFalse(L3 in s.lessons.map { it.id })
    }

    @Test
    fun `two lessons with the same name both show`() {
        val real = cameralessContent()
        val same: Content = real.copy(lessons = real.lessons + (L2 to real.lessons.getValue(L2).copy(name = real.lessons.getValue(L1).name)))
        val c = testContainer(content = same)
        runBlocking { c.best.save(L1.v, done) }
        val rows = list(c).lessons
        assertEquals(listOf(L1, L2), rows.map { it.id })
        assertEquals(1, rows.map { it.name }.toSet().size)
    }

    @Test
    fun `FR-67 Review my mistakes lists the signs missed lately and a sign answered right leaves it`() {
        val c = testContainer()
        val (a, b) = signs(c, L1)
        miss(c, a)
        miss(c, b)
        assertEquals(2, list(c).mistakes)
        val vm = run(c, PracticeKind.MISTAKES)
        assertEquals(2, (vm.view.value as PracticeRunView.WatchPick).state.count.total)
        val end = vm.play { true }
        assertEquals(PracticeEnd(cleared = 2, left = 0), end.state.practice)
        assertEquals(0, list(c).mistakes)
    }

    @Test
    fun `a wrong answer in practice adds the sign to the mistakes`() {
        val c = testContainer()
        run(c, PracticeKind.SHUFFLE).play { it != 0 }
        assertEquals(listOf(signs(c, L1)[0]), missed(c))
    }

    @Test
    fun `Review my mistakes with no mistakes shows the empty state`() {
        val c = testContainer()
        miss(c, SignId("no-such-sign")) // a stored row the content lacks counts nowhere
        assertEquals(0, list(c).mistakes)
        assertEquals(PracticeRunView.Empty, run(c, PracticeKind.MISTAKES).view.value)
    }

    @Test
    fun `FR-68 Shuffle mixes signs from more than one unlocked lesson and none from a locked one`() {
        val c = testContainer(rng = firstThen(0, 7))
        runBlocking { c.best.save(L1.v, done) }
        val vm = run(c, PracticeKind.SHUFFLE)
        assertEquals(c.numbers.practice.setSize, (vm.view.value as PracticeRunView.WatchPick).state.count.total)
        vm.play { false } // every sign asked joins the mistakes
        val asked = missed(c)
        assertTrue(asked.toString(), asked.any { it in signs(c, L1) } && asked.any { it in signs(c, L2) })
        assertTrue(asked.none { it in signs(c, L3) })
    }

    @Test
    fun `FR-69 practice never writes a best result and never lowers stars, mastery or points`() {
        val c = testContainer()
        runBlocking { c.best.save(L1.v, done) }
        val before = runBlocking { c.best.all() }
        run(c, PracticeKind.SHUFFLE).play { true }
        run(c, PracticeKind.LESSON, L1).play { false }
        run(c, PracticeKind.MISTAKES).play { true }
        assertEquals(before, runBlocking { c.best.all() })
        assertNull("a practice set keeps no saved run (F-187)", runBlocking { c.run.get("shuffle") ?: c.run.get("mistakes") ?: c.run.get(L1.v) })
        // The holder has no way to write a best row at all: only the notes (FR-69).
        assertFalse(File("src/main/kotlin/features/session/PracticeRunViewModel.kt").readText().contains("best.save"))
    }

    @Test
    fun `practice may change the per-sign notes`() {
        val c = testContainer()
        val a = signs(c, L1)[0]
        miss(c, a)
        run(c, PracticeKind.SHUFFLE).play { true }
        assertEquals(false, runBlocking { c.notes.all() }.single { it.sign == a }.missed)
    }

    @Test
    fun `the last item ends on the practice end state and Back to Practice returns to the list`() {
        val c = testContainer()
        val end = run(c, PracticeKind.SHUFFLE).play { it < 3 }.state
        assertEquals(listOf(3, 5), listOf(end.right, end.total))
        assertEquals(PracticeEnd(cleared = 0, left = 2), end.practice)
        assertNull(end.passed)
        val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(HomeRoute) {
                composable<HomeRoute> {}
                composable<PracticeRoute> {}
                composable<PracticeRunRoute> {}
            }
        }
        val nav = Nav(controller) {}
        nav.tab(PracticeRoute)
        nav.practiceRun(PracticeKind.SHUFFLE)
        nav.practice()
        val stack = controller.currentBackStack.value.map { it.destination }.filter { it !is NavGraph }
        assertEquals(2, stack.size) // Home and Practice: the set left no entry behind
        assertTrue(stack.last().hasRoute(PracticeRoute::class))
    }

    @Test
    fun `a locked lesson's replay goes back to the list and writes nothing`() {
        val c = testContainer()
        assertEquals(PracticeRunView.Refused, run(c, PracticeKind.LESSON, L3).view.value)
        assertTrue(runBlocking { c.notes.all().isEmpty() && c.best.all().isEmpty() })
    }

    // S3-25b: the camera items (F-217, F-222; FR-45, FR-54, FR-58, FR-67, FR-69), after the questions and before the end

    private fun cameraContainer(vararg script: CheckAnswer, content: Content = contentWithCameraSign("sign-a"), opened: Opened = memoryDb()): Pair<AppContainer, FakeChecker> {
        val fake = FakeChecker(script.toList())
        return testContainer(checker = { fake }, content = content, opened = opened).also { runBlocking { it.best.save(L1.v, done) } } to fake
    }

    /** The replay of Lesson 1, every question right: the screen after the last one. */
    private fun replay(c: AppContainer) = run(c, PracticeKind.LESSON, L1).apply { quiz { true } }

    private inline fun <reified V : PracticeRunView> PracticeRunViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    /** One event, then the view of [V] it leads to. */
    private inline fun <reified V : PracticeRunView> PracticeRunViewModel.to(f: PracticeRunViewModel.() -> Unit): V {
        f()
        settle { view.value is V }
        return at()
    }

    @Test
    fun `practice the camera item shows after the last question and the end shows after it`() {
        val (c, fake) = cameraContainer(Matched, Matched, content = contentWithTwoCameraSigns())
        val vm = replay(c)
        assertTrue(vm.at<CameraView.Permission>().state.header.let { it.cameraOff && !it.noCamera })
        assertEquals(0, fake.starts)
        assertFalse(vm.to<CameraView.Ready> { cameraRun.allow() }.state.header.cameraOff)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        val second = vm.to<CameraView.Ready> { cameraRun.next() }.state // the second item: the camera was already allowed
        assertEquals(SignId("sign-b") to 2, second.sign.id to second.count.n)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        val end = vm.to<PracticeRunView.End> { cameraRun.next() }.state
        assertEquals(listOf(5, 5), listOf(end.right, end.total))
        assertEquals(PracticeEnd(cleared = 0, left = 0), end.practice)
        assertEquals(fake.starts, fake.stops)
        assertFalse(vm.cameraRun.cameraOn)
    }

    @Test
    fun `FR-45 Skip for now on the camera item still reaches the end`() {
        val (c, fake) = cameraContainer()
        val vm = replay(c)
        vm.at<CameraView.Permission>()
        val end = vm.to<PracticeRunView.End> { cameraRun.skip() }.state
        assertEquals(listOf(5, 5), listOf(end.right, end.total))
        assertEquals(0, fake.starts)

        // Skip tapped while a miss is still being saved: the late miss never undoes the skip, and the end counts it.
        val (c2) = cameraContainer(NotMatched(MissHint.MORE_LIGHT), NotMatched(MissHint.MORE_LIGHT), content = contentWithTwoCameraSigns())
        val late = replay(c2)
        late.to<CameraView.Ready> { cameraRun.allow() }
        fun missThenSkip() {
            late.cameraRun.startTry()
            main.scheduler.runCurrent() // up to the note's own database read
            late.cameraRun.skip()
        }
        missThenSkip()
        settle { late.view.value is CameraView.Ready && missed(c2).size == 1 }
        assertEquals(SignId("sign-b"), late.at<CameraView.Ready>().state.sign.id)
        missThenSkip()
        settle { (late.view.value as? PracticeRunView.End)?.state?.practice == PracticeEnd(cleared = 0, left = 2) }
    }

    @Test
    fun `FR-58 FR-67 a camera pass writes firstTryPass and a camera miss joins the mistakes`() {
        val a = SignId("sign-a")
        val (c) = cameraContainer(Matched)
        replay(c).apply { to<CameraView.Ready> { cameraRun.allow() } }.to<CameraView.Passed> { cameraRun.startTry() }
        assertEquals(true to false, runBlocking { c.notes.all() }.single { it.sign == a }.let { it.firstTryPass to it.missed })

        val (c2) = cameraContainer(NotMatched(MissHint.MORE_LIGHT))
        val vm = replay(c2)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Missed> { cameraRun.startTry() }
        assertEquals(listOf(a), missed(c2))
        assertEquals(PracticeEnd(cleared = 0, left = 1), vm.to<PracticeRunView.End> { cameraRun.skip() }.state.practice)
    }

    @Test
    fun `FR-69 a camera pass writes no best row and no saved run`() {
        val opened = memoryDb()
        val (c) = cameraContainer(Matched, opened = opened)
        val before = runBlocking { c.best.all() }
        for (table in listOf("best", "run")) for (write in listOf("INSERT", "UPDATE", "DELETE")) {
            opened.sql("CREATE TRIGGER no_${table}_$write BEFORE $write ON $table BEGIN SELECT RAISE(ABORT, 'practice wrote $table'); END")
        }
        val vm = replay(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        vm.to<PracticeRunView.End> { cameraRun.next() }
        assertEquals(before, runBlocking { c.best.all() })
        assertNull(runBlocking { c.run.get("lesson") ?: c.run.get(L1.v) })
    }

    @Test
    fun `FR-54 F-217 Close and onCleared on a camera screen stop the camera once`() {
        val (c, fake) = cameraContainer()
        val vm = replay(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.close()
        assertEquals(1 to false, fake.stops to vm.cameraRun.cameraOn)
        ViewModelStore().apply { put("practice", vm) }.clear()
        assertEquals(1 to 1, fake.starts to fake.stops)
        val (c2, on) = cameraContainer()
        val cleared = replay(c2)
        cleared.to<CameraView.Ready> { cameraRun.allow() }
        ViewModelStore().apply { put("practice", cleared) }.clear()
        assertEquals(1 to false, on.stops to cleared.cameraRun.cameraOn)

        // The app left the screen (ON_STOP): the camera goes off and waits to be asked for again.
        val (c3, parked) = cameraContainer()
        val away = replay(c3)
        away.to<CameraView.Ready> { cameraRun.allow() }
        away.to<CameraView.Permission> { c3.stopCamera.tryEmit(Unit) }
        assertEquals(listOf(1, 1), listOf(parked.starts, parked.stops))

        // Closed while the first item is ending: the second item never turns the allowed camera on again.
        val (c4, left) = cameraContainer(Matched, content = contentWithTwoCameraSigns())
        val closed = replay(c4)
        closed.to<CameraView.Ready> { cameraRun.allow() }
        closed.to<CameraView.Passed> { cameraRun.startTry() }
        closed.cameraRun.next()
        closed.close()
        main.scheduler.advanceUntilIdle()
        assertEquals(listOf(1, 1), listOf(left.starts, left.stops))
        assertNull(closed.cameraRun.screen.value)
    }

    @Test
    fun `FR-48 with the camera list empty the set ends at the last question as before`() {
        val (c, fake) = cameraContainer(content = cameralessContent())
        val end = replay(c).at<PracticeRunView.End>().state
        assertEquals(listOf(5, 5), listOf(end.right, end.total))
        assertEquals(PracticeEnd(cleared = 0, left = 0), end.practice)
        assertTrue(end.header.noCamera)
        assertEquals(0, fake.starts)
    }

    @Test
    fun `a failed read at the end of the camera item opens the item again with Skip for now`() {
        val opened = memoryDb()
        val (c, fake) = cameraContainer(Matched, Matched, opened = opened)
        val vm = replay(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("ALTER TABLE notes RENAME TO away")
        vm.to<CameraView.Permission> { cameraRun.next() } // the camera waits to be asked for again (FR-54)
        assertEquals(1 to 1, fake.starts to fake.stops)
        opened.sql("ALTER TABLE away RENAME TO notes")
        // The item asks its passed sign again, and the set still ends.
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        vm.to<PracticeRunView.End> { cameraRun.next() }

        // A skip whose end cannot be read keeps a screen with Skip for now, never a spinner.
        val skipped = replay(c)
        skipped.at<CameraView.Permission>()
        opened.sql("ALTER TABLE notes RENAME TO away")
        assertEquals(CheckerFailure.STOPPED, skipped.to<CameraView.CheckerLoading> { cameraRun.skip() }.state.failure)
        opened.sql("ALTER TABLE away RENAME TO notes")
        skipped.to<PracticeRunView.End> { cameraRun.skip() }
    }

    // Sign Check later (S3-26b; FR-134, F-198, F-199, F-228): sign-a, a sign of Lesson 1, is on the camera list.

    @Test
    fun `FR-134 the Sign Check later list holds a lesson with a passed quiz and no Sign Check`() {
        val c = testContainer(content = contentWithCameraSign("sign-a"))
        runBlocking { c.best.save(L1.v, done) }
        assertEquals(listOf(SignCheckItem(L1, c.content.lessons.getValue(L1).name.get("en"))), list(c).signCheck)
    }

    @Test
    fun `the Sign Check later list is empty when no lesson is offered`() {
        val passed = testContainer(content = contentWithCameraSign("sign-a"))
        runBlocking { passed.best.save(L1.v, done.copy(signCheckPassed = true)) }
        assertEquals("Sign Check passed", emptyList<SignCheckItem>(), list(passed).signCheck)
        val cameraless = testContainer()
        runBlocking { cameraless.best.save(L1.v, done) }
        assertEquals("no camera sign", emptyList<SignCheckItem>(), list(cameraless).signCheck)
    }

    @Test
    fun `onSignCheckLater opens SignCheckRoute with that lesson id`() {
        val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(PracticeRoute) {
                composable<PracticeRoute> {}
                composable<SignCheckRoute> {}
            }
        }
        PracticeViewModel(testContainer()).onSignCheckLater(Nav(controller) {}, L1)
        assertEquals(SignCheckRoute(L1.v), controller.currentBackStackEntry!!.toRoute<SignCheckRoute>())
    }

    // Room is not on this module's class path, so the statement goes in by reflection.
    private fun Opened.sql(s: String) {
        fun Any.call(name: String): Any = javaClass.getMethod(name).invoke(this)!!
        (db as Any).call("getOpenHelper").call("getWritableDatabase").let { it.javaClass.getMethod("execSQL", String::class.java).invoke(it, s) }
    }
}
