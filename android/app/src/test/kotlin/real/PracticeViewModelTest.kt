package ph.fslquest.app.real

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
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
import ph.fslquest.app.features.practice.PracticeViewModel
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

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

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
        PracticeRunViewModel(c, kind, lesson, c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is PracticeRunView.Loading } }

    private fun PracticeRunViewModel.tap(f: PracticeRunViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    /** Answers every question, right or wrong as [right] says for each, until the end. */
    private fun PracticeRunViewModel.play(right: (Int) -> Boolean): PracticeRunView.End {
        var i = 0
        while (true) {
            val v = view.value as? PracticeRunView.WatchPick ?: break
            tap { pick(if (right(i)) 0 else 1) }
            assertEquals(right(i), (view.value as PracticeRunView.WatchPick).state.result?.right)
            tap { next() }
            i++
        }
        return view.value as PracticeRunView.End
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
}
