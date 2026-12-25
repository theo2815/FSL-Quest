package ph.fslquest.app.real

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import kotlin.reflect.KClass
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.SignCheckRoute
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.SignCheckLaterView
import ph.fslquest.app.features.session.SignCheckLaterViewModel
import ph.fslquest.app.features.session.sessionGraph
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CardId
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.SignNote
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus
import ph.fslquest.data.Lang
import ph.fslquest.data.Opened
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.MissHint
import ph.fslquest.ui.theme.FslTheme

/**
 * Sign Check later (S3-26a; FR-134, FR-32, FR-45, FR-54, FR-58; F-191, F-198, F-199, F-228, F-268): the camera-only run of
 * a lesson over the real Lesson 1 content, the real numbers and a database in memory, the twin of the website's
 * signcheck.holder.test.ts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class SignCheckLaterViewModelTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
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
    private val ALPHABET = CardId("alphabet")
    private val A = SignId("sign-a")
    private val quizPassed = Best(quiz = 5, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)

    private fun container(
        vararg script: CheckAnswer,
        content: Content = contentWithCameraSign("sign-a"),
        best: Best? = quizPassed,
        opened: Opened = memoryDb(),
    ): Pair<AppContainer, FakeChecker> {
        val fake = FakeChecker(script.toList())
        val c = testContainer(checker = { fake }, content = content, opened = opened)
        if (best != null) runBlocking { c.best.save(L1.v, best) }
        return c to fake
    }

    private fun open(c: AppContainer, id: LessonId = L1) =
        SignCheckLaterViewModel(c, id, c.text.inLang(Lang.EN)).also { vm ->
            holders += vm
            settle { vm.view.value != SignCheckLaterView.Loading }
        }

    private inline fun <reified V : SignCheckLaterView> SignCheckLaterViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    /** One event, then the view of [V] it leads to. */
    private inline fun <reified V : SignCheckLaterView> SignCheckLaterViewModel.to(f: SignCheckLaterViewModel.() -> Unit): V {
        f()
        settle { view.value is V }
        return at()
    }

    /** From the camera permission to the first try's pass. */
    private fun SignCheckLaterViewModel.pass() {
        to<CameraView.Ready> { cameraRun.allow() }
        to<CameraView.Passed> { cameraRun.startTry() }
    }

    private fun SignCheckLaterViewModel.toEnd(f: SignCheckLaterViewModel.() -> Unit) {
        assertNull(done.value)
        f()
        settle { done.value != null }
        assertEquals(ALPHABET, done.value)
    }

    private fun best(c: AppContainer) = runBlocking { c.best.get(L1.v) }
    private fun notes(c: AppContainer) = runBlocking { c.notes.all() }
    private fun status(b: Best) = lessonStatus(LessonFacts(false, true, b.quizPassed, b.signCheckPassed, b.completed, cameraSigns = 1))

    /** Refused: no camera, and nothing written but the [row] that was there. */
    private fun refused(row: Best?, content: Content = contentWithCameraSign("sign-a")) {
        val (c, fake) = container(content = content, best = row)
        val vm = open(c)
        vm.at<SignCheckLaterView.Refused>()
        vm.cameraRun.allow()
        main.scheduler.advanceUntilIdle()
        assertEquals(0, fake.starts)
        assertEquals(row, best(c))
        assertTrue(notes(c).isEmpty())
        assertNull(runBlocking { c.run.latest() })
        assertNull(vm.done.value)
    }

    @Test
    fun `FR-134 the plan has only camera steps, one for each camera sign of the lesson`() {
        val (c, fake) = container(Matched, Matched, content = contentWithTwoCameraSigns())
        val vm = open(c)
        assertTrue(vm.at<CameraView.Permission>().state.header.let { it.part == 2 && it.cameraOff && !it.noCamera })
        assertEquals(0, fake.starts)
        val first = vm.to<CameraView.Ready> { cameraRun.allow() }.state
        assertEquals(listOf(A, 1, 2), listOf(first.sign.id, first.count.n, first.count.total))
        assertFalse(first.header.cameraOff)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        assertFalse(best(c)!!.signCheckPassed) // one sign of two
        val second = vm.to<CameraView.Ready> { cameraRun.next() }.state
        assertEquals(SignId("sign-b") to 2, second.sign.id to second.count.n)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        assertTrue(best(c)!!.signCheckPassed)
        vm.toEnd { cameraRun.next() }
    }

    @Test
    fun `a lesson whose quiz is not passed refuses and writes nothing`() {
        refused(null)
        refused(quizPassed.copy(quizPassed = false, completed = false, passedAt = null))
        refused(quizPassed.copy(completed = false)) // left at its camera step: its own saved run resumes there (F-268)
        refused(quizPassed, content = cameralessContent()) // and one with no camera sign
    }

    @Test
    fun `a lesson whose Sign Check is passed refuses and writes nothing`() = refused(quizPassed.copy(signCheckPassed = true))

    @Test
    fun `FR-134 a pass saves signCheckPassed and the lesson reads mastered`() {
        val (c) = container(Matched)
        assertEquals(Status.COMPLETED, status(best(c)!!))
        open(c).pass()
        assertEquals(Status.MASTERED, status(best(c)!!))
    }

    @Test
    fun `after the last sign the course quest map opens, also when the save fails`() {
        val (c) = container(Matched)
        val vm = open(c)
        vm.pass()
        vm.toEnd { cameraRun.next() }

        for (table in listOf("best", "badges")) {
            val opened = memoryDb()
            val (c2) = container(Matched, opened = opened)
            val failing = open(c2)
            failing.pass()
            opened.sql("ALTER TABLE $table RENAME TO away")
            failing.toEnd { cameraRun.next() }
        }

        // A pass whose own save failed: the skip that follows still leads on, and the pass is kept.
        val opened = memoryDb()
        val (c3) = container(Matched, opened = opened)
        val late = open(c3)
        late.to<CameraView.Ready> { cameraRun.allow() }
        opened.sql("ALTER TABLE best RENAME TO away")
        late.to<CameraView.CheckerLoading> { cameraRun.startTry() }
        opened.sql("ALTER TABLE away RENAME TO best")
        late.toEnd { cameraRun.skip() }
        assertTrue(best(c3)!!.signCheckPassed)
    }

    @Test
    fun `a pass lowers neither the stars the points nor quizPassed of the best row`() {
        val (c) = container(Matched)
        val vm = open(c)
        vm.pass()
        vm.toEnd { cameraRun.next() }
        assertEquals(quizPassed.copy(signCheckPassed = true), best(c))
    }

    @Test
    fun `FR-45 Skip for now leaves the best row as it was`() {
        val (c, fake) = container()
        open(c).toEnd { cameraRun.skip() } // from the permission screen: the camera never went on
        assertEquals(quizPassed, best(c))
        assertEquals(0, fake.starts)
        val (c2, on) = container()
        val ready = open(c2)
        ready.to<CameraView.Ready> { cameraRun.allow() }
        ready.toEnd { cameraRun.skip() }
        assertEquals(quizPassed, best(c2))
        assertEquals(1 to 1, on.starts to on.stops)

        // Skip tapped while a miss is still being saved: the late miss never undoes the skip, so each sign is left once.
        val (c3) = container(NotMatched(MissHint.MORE_LIGHT), NotMatched(MissHint.MORE_LIGHT), content = contentWithTwoCameraSigns())
        val late = open(c3)
        late.to<CameraView.Ready> { cameraRun.allow() }
        fun missThenSkip() {
            late.cameraRun.startTry()
            main.scheduler.runCurrent() // up to the note's own database read
            late.cameraRun.skip()
        }
        missThenSkip()
        settle { late.view.value is CameraView.Ready && notes(c3).size == 1 }
        assertEquals(SignId("sign-b"), late.at<CameraView.Ready>().state.sign.id)
        late.toEnd { missThenSkip() }
        assertEquals(quizPassed, best(c3))

        // A skip while the best row cannot be saved leaves one sign, never two.
        val opened = memoryDb()
        val (c4) = container(content = contentWithTwoCameraSigns(), opened = opened)
        val broken = open(c4)
        opened.sql("ALTER TABLE best RENAME TO away")
        broken.cameraRun.skip()
        settle { (broken.view.value as? CameraView.Permission)?.state != null && broken.cameraRun.signs == listOf(SignId("sign-b")) }
        broken.toEnd { cameraRun.skip() }
    }

    @Test
    fun `the run is never saved`() {
        val opened = memoryDb()
        val (c) = container(Matched, opened = opened)
        opened.sql("CREATE TRIGGER no_run BEFORE INSERT ON run BEGIN SELECT RAISE(ABORT, 'the camera-only run was saved'); END")
        val vm = open(c)
        vm.pass()
        vm.toEnd { cameraRun.next() }
        assertNull(runBlocking { c.run.get(L1.v) ?: c.run.latest() })
    }

    @Test
    fun `FR-54 Close and onCleared stop the camera once`() {
        val (c, fake) = container()
        val vm = open(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.close()
        assertEquals(1 to false, fake.stops to vm.cameraRun.cameraOn)
        ViewModelStore().apply { put("signcheck", vm) }.clear()
        assertEquals(1 to 1, fake.starts to fake.stops)
        assertEquals(quizPassed, best(c))
        val (c2, on) = container()
        val cleared = open(c2)
        cleared.to<CameraView.Ready> { cameraRun.allow() }
        ViewModelStore().apply { put("signcheck", cleared) }.clear()
        assertEquals(1 to false, on.stops to cleared.cameraRun.cameraOn)

        // The app left the screen (ON_STOP): the camera goes off and waits to be asked for again.
        val (c3, parked) = container()
        val away = open(c3)
        away.to<CameraView.Ready> { cameraRun.allow() }
        away.to<CameraView.Permission> { c3.stopCamera.tryEmit(Unit) }
        assertEquals(1 to 1, parked.starts to parked.stops)

        // Closed while the first sign is ending: the second one never turns the allowed camera on again.
        val (c4, left) = container(Matched, content = contentWithTwoCameraSigns())
        val closed = open(c4)
        closed.pass()
        closed.cameraRun.next()
        closed.close()
        main.scheduler.advanceUntilIdle()
        assertEquals(1 to 1, left.starts to left.stops)
        assertNull(closed.cameraRun.screen.value)
    }

    @Test
    fun `an unknown lesson shows missing and writes nothing`() {
        for (id in listOf("", "lesson-nope", "a/b?c#%")) {
            val (c, fake) = container(best = null)
            val vm = open(c, LessonId(id))
            vm.at<SignCheckLaterView.Missing>()
            assertNull(vm.card)
            assertTrue(runBlocking { c.best.all().isEmpty() && c.notes.all().isEmpty() && c.run.latest() == null })
            assertEquals(0, fake.starts)
        }
    }

    @Test
    fun `FR-58 a first try camera pass writes the note like a lesson does`() {
        val (c) = container(Matched)
        open(c).pass()
        assertEquals(SignNote(A, missed = false, missedAt = null, firstTryPass = true), notes(c).single())
    }

    @Test
    fun `SignCheckRoute opens the camera-only run and Nav signCheck passes the lessonId`() {
        Dispatchers.resetMain() // the screens run on the real main thread
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA) // the phone said yes before
        val (c, fake) = container(Matched)
        val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
        val nav = Nav(controller) {}
        fun words(key: TextKey) = c.text.t(key)
        fun shows(key: TextKey) = rule.waitUntil(10_000) { rule.onAllNodesWithText(words(key)).fetchSemanticsNodes().isNotEmpty() }
        fun scrollAndTap(key: TextKey) = rule.onNodeWithText(words(key)).performScrollTo().performClick()
        fun waitFor(route: KClass<*>) = rule.waitUntil(10_000) {
            rule.waitForIdle() // the main thread's own work: the database's answer, then the move
            controller.currentBackStackEntry?.destination?.hasRoute(route) == true
        }
        fun stack() = controller.currentBackStack.value.map { it.destination }.filter { it !is NavGraph }.map { it.route!!.substringAfterLast('.').substringBefore('/') }
        fun systemBack() {
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.waitForIdle()
        }
        var mapLoads = 0 // the quest map reads its facts again each time it shows (homeGraph)
        rule.setContent {
            FslTheme {
                NavHost(controller, startDestination = HomeRoute) {
                    composable<HomeRoute> {}
                    composable<CourseRoute> { LaunchedEffect(Unit) { mapLoads++ } }
                    composable<PracticeRoute> {}
                    sessionGraph(c, nav)
                }
            }
        }
        // From the quest map: Back closes the run on that same map, and the run leaves no entry behind.
        rule.runOnUiThread { nav.course(ALPHABET) }
        rule.waitUntil(10_000) { rule.waitForIdle(); mapLoads == 1 }
        rule.runOnUiThread { nav.signCheck(L1) }
        shows(TextKeys.s16_on)
        assertEquals(L1.v, controller.currentBackStackEntry!!.toRoute<SignCheckRoute>().lessonId)
        systemBack()
        assertEquals(listOf("HomeRoute", "CourseRoute"), stack())
        rule.waitUntil(10_000) { rule.waitForIdle(); mapLoads == 2 }

        // From Practice: after the last sign the course's quest map opens, and Back from it goes to Practice, not to the run.
        rule.runOnUiThread { nav.home(); nav.practice(); nav.signCheck(L1) }
        shows(TextKeys.s16_on)
        scrollAndTap(TextKeys.s16_on)
        shows(TextKeys.btn_start)
        rule.onNodeWithText(words(TextKeys.btn_start)).performClick() // under the page, which scrolls without it
        shows(TextKeys.btn_next)
        scrollAndTap(TextKeys.btn_next)
        waitFor(CourseRoute::class)
        assertEquals(ALPHABET.v, controller.currentBackStackEntry!!.toRoute<CourseRoute>().card)
        assertEquals(listOf("HomeRoute", "PracticeRoute", "CourseRoute"), stack())
        assertEquals(1 to 1, fake.starts to fake.stops)

        // Mastered now, so its address is refused: Home, with nothing under it.
        rule.runOnUiThread { nav.signCheck(L1) }
        waitFor(HomeRoute::class)
        assertEquals(listOf("HomeRoute"), stack())
    }

    // Room is not on this module's class path, so the statement goes in by reflection.
    private fun Opened.sql(s: String) {
        fun Any.call(name: String): Any = javaClass.getMethod(name).invoke(this)!!
        (db as Any).call("getOpenHelper").call("getWritableDatabase").let { it.javaClass.getMethod("execSQL", String::class.java).invoke(it, s) }
    }
}
