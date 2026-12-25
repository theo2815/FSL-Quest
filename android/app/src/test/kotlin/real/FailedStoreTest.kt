package ph.fslquest.app.real

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.testing.TestNavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.App
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.LanguageRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.ProgressRoute
import ph.fslquest.app.SettingsRoute
import ph.fslquest.app.WelcomeRoute
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.ChallengeView
import ph.fslquest.app.features.session.ChallengeViewModel
import ph.fslquest.app.features.session.FinalQuestView
import ph.fslquest.app.features.session.FinalQuestViewModel
import ph.fslquest.app.features.session.LessonView
import ph.fslquest.app.features.session.LessonViewModel
import ph.fslquest.app.features.session.PracticeRunView
import ph.fslquest.app.features.session.PracticeRunViewModel
import ph.fslquest.app.features.session.SignCheckLaterView
import ph.fslquest.app.features.session.SignCheckLaterViewModel
import ph.fslquest.app.features.session.StoreFailed
import ph.fslquest.app.features.session.sessionGraph
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.Content
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.QuizKind
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Lang
import ph.fslquest.data.Opened
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.ui.MatchSide
import ph.fslquest.ui.theme.FslTheme

/**
 * A failed database read or save in the five run holders and the main screens (NFR-33, NFR-40): it never closes the app,
 * never moves the run past what was saved, never shows empty progress as if it were true, and always leaves a way on or out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class FailedStoreTest {
    // It also fails a test when a holder leaves an exception uncaught, which closes the app on a phone.
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val main = StandardTestDispatcher()
    private val holders = mutableListOf<ViewModel>()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        main.end(holders)
        Dispatchers.resetMain()
    }

    private val lesson = "lesson-alphabet-1"
    private val challenge = "challenge-alphabet-1"
    private val final = "final-alphabet"
    private val quizPassed = Best(quiz = 5, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)

    private val opened = memoryDb()
    private fun container(content: Content = cameralessContent()) = testContainer(opened = opened, content = content, checker = { FakeChecker(listOf(CheckAnswer.Matched)) })

    private fun hide(table: String) = opened.sql("ALTER TABLE $table RENAME TO away")
    private fun show(table: String) = opened.sql("ALTER TABLE away RENAME TO $table")
    private fun refuse(event: String) = opened.sql("CREATE TRIGGER refuse BEFORE $event BEGIN SELECT RAISE(ABORT, 'disk full'); END")
    private fun accept() = opened.sql("DROP TRIGGER refuse")

    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    private fun <V : ViewModel> V.held(): V = also { holders += it }

    /** One event whose work ends, whatever it changes. */
    private fun <V : ViewModel> V.end(f: V.() -> Unit) {
        val jobs = viewModelScope.coroutineContext.job.children.toSet()
        f()
        settle { viewModelScope.coroutineContext.job.children.none { it !in jobs } }
    }

    /** The holder opens on the failed screen, a try that fails stays there, and one that works goes on. */
    private fun <T> opensAfter(table: String, view: StateFlow<T>, tryAgain: () -> Unit, loading: T): T {
        settle { view.value == StoreFailed }
        tryAgain()
        assertEquals(loading, view.value)
        settle { view.value == StoreFailed }
        show(table)
        tryAgain()
        settle { view.value != StoreFailed && view.value != loading }
        return view.value
    }

    private fun saved(c: AppContainer, id: String): SavedRun? = runBlocking { c.run.get(id) }
    private fun best(c: AppContainer, id: String) = runBlocking { c.best.get(id) }

    /** Answers the saved run's question right, by its events. */
    private fun ViewModel.answerRight(c: AppContainer, id: String, pick: (Int) -> Unit, pair: (MatchSide, Int) -> Unit) {
        val q = saved(c, id)!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
        if (q.kind == QuizKind.WATCH_PICK) return end { pick(q.options.indexOf(q.sign)) }
        for ((i, s) in q.options.withIndex()) {
            end { pair(MatchSide.SIGN, i) }
            end { pair(MatchSide.MEANING, q.options.sortedBy { it.v }.indexOf(s)) }
        }
    }

    private fun lesson(c: AppContainer) = LessonViewModel(c, LessonId(lesson)).held()
    private fun LessonViewModel.answer(c: AppContainer) = answerRight(c, lesson, ::pick, ::pick)
    private fun LessonViewModel.toQuiz() = apply {
        settle { view.value != LessonView.Loading }
        while (view.value is LessonView.Intro || view.value is LessonView.Learn) end { next() }
    }

    /** The last question is answered: Next settles the quiz. */
    private fun LessonViewModel.toLastNext(c: AppContainer) = apply {
        toQuiz()
        while (true) {
            answer(c)
            if (saved(c, lesson)!!.let { it.state.index == it.plan.gateAfter }) return@apply
            end { next() }
        }
    }

    private fun ChallengeViewModel.toLastNext(c: AppContainer) = apply {
        settle { view.value != ChallengeView.Loading }
        end { begin() }
        while (true) {
            answerRight(c, challenge, ::pick, ::pick)
            if (saved(c, challenge)!!.let { it.state.index == it.plan.gateAfter }) return@apply
            end { next() }
        }
    }

    private fun FinalQuestViewModel.toLastNext(c: AppContainer) = apply {
        settle { view.value != FinalQuestView.Loading }
        end { begin() }
        while (true) {
            answerRight(c, final, ::pick, ::pick)
            if (saved(c, final)!!.let { it.state.index == it.plan.gateAfter }) return@apply
            end { next() }
        }
    }

    @Test
    fun `a lesson whose run cannot be read opens at its saved step once it can`() {
        val c = container()
        lesson(c).toQuiz().answer(c)
        val before = saved(c, lesson)!!
        hide("run")
        val vm = lesson(c)
        opensAfter("run", vm.view, vm::tryAgain, LessonView.Loading)
        assertTrue("the view is ${vm.view.value}", vm.view.value is LessonView.WatchPick || vm.view.value is LessonView.Match)
        assertEquals(before, saved(c, lesson))
    }

    @Test
    fun `a Challenge whose run cannot be read opens once it can`() {
        hide("run")
        val vm = ChallengeViewModel(container(), ChallengeId(challenge)).held()
        assertTrue(opensAfter("run", vm.view, vm::tryAgain, ChallengeView.Loading) is ChallengeView.Start)
    }

    @Test
    fun `a Final Quest whose run cannot be read opens once it can`() {
        hide("run")
        val vm = FinalQuestViewModel(container(), FinalQuestId(final)).held()
        assertTrue(opensAfter("run", vm.view, vm::tryAgain, FinalQuestView.Loading) is FinalQuestView.Start)
    }

    @Test
    fun `a practice set whose results cannot be read opens once they can`() {
        hide("best")
        val vm = PracticeRunViewModel(container(), PracticeKind.LESSON, LessonId(lesson)).held()
        assertTrue(opensAfter("best", vm.view, vm::tryAgain, PracticeRunView.Loading) is PracticeRunView.WatchPick)
    }

    @Test
    fun `Sign Check later whose best row cannot be read opens once it can, the camera off`() {
        val c = container(contentWithCameraSign("sign-a"))
        runBlocking { c.best.save(lesson, quizPassed) }
        hide("best")
        val vm = SignCheckLaterViewModel(c, LessonId(lesson)).held()
        assertTrue(opensAfter("best", vm.view, vm::tryAgain, SignCheckLaterView.Loading) is CameraView.Permission)
        assertEquals(false, vm.cameraRun.cameraOn)
    }

    @Test
    fun `an answer that cannot be saved is not counted and can be given again`() {
        val c = container()
        val vm = lesson(c).toQuiz()
        val (view, run) = vm.view.value to saved(c, lesson)
        val q = (run!!.plan.steps[run.state.index] as Step.Quiz).item
        assertEquals(QuizKind.WATCH_PICK, q.kind)
        refuse("INSERT ON run")
        vm.end { pick(q.options.indexOf(q.sign)) }
        assertEquals(view to run, vm.view.value to saved(c, lesson))
        accept()
        vm.answer(c)
        assertEquals(true, (vm.view.value as LessonView.WatchPick).state.result?.right)
        assertEquals(1, saved(c, lesson)!!.state.answers.size)
    }

    @Test
    fun `a lesson result whose best row or badges cannot be saved is saved by Try again`() {
        for (table in listOf("best", "badges")) {
            val c = container()
            runBlocking { c.run.clear(lesson) }
            opened.sql("DELETE FROM best")
            opened.sql("DELETE FROM badges")
            val vm = lesson(c).toLastNext(c)
            refuse("INSERT ON $table")
            vm.end { next() }
            assertEquals(StoreFailed, vm.view.value)
            assertEquals(Phase.RESULT, saved(c, lesson)!!.state.phase)
            vm.tryAgain()
            settle { vm.view.value == StoreFailed }
            accept()
            vm.tryAgain()
            settle { vm.view.value is LessonView.QuizResult }
            assertTrue(best(c, lesson)!!.quizPassed)
            vm.end { next() }
            assertEquals(table, 1, (vm.view.value as LessonView.Summary).state.badges.count { it.name == c.text.t(TextKeys.badge_perfect) })
            // The summary stays, with its run, until the run can be cleared.
            refuse("DELETE ON run")
            vm.end { continueAfterSummary() }
            assertEquals(false, vm.left.value)
            assertNotNull(saved(c, lesson))
            accept()
            vm.end { continueAfterSummary() }
            assertEquals(true, vm.left.value)
        }
    }

    @Test
    fun `a lesson completed as it reopens still names its badges when its run is saved only by Try again`() {
        val c = container(contentWithCameraSign("sign-a"))
        lesson(c).toLastNext(c).run {
            end { next() }
            end { next() }
            cameraRun.allow()
            settle { view.value is CameraView.Ready }
            cameraRun.startTry()
            settle { view.value is CameraView.Passed } // closed here: its last item is over
        }
        refuse("INSERT ON run")
        val vm = lesson(c)
        settle { vm.view.value == StoreFailed }
        accept()
        vm.tryAgain()
        settle { vm.view.value is LessonView.Summary }
        val names = listOf(TextKeys.badge_first, TextKeys.badge_perfect).map { c.text.t(it) }
        assertEquals(names, (vm.view.value as LessonView.Summary).state.badges.map { it.name })
        assertEquals(Phase.DONE, saved(c, lesson)!!.state.phase)
    }

    @Test
    fun `a Challenge result that cannot be saved is saved by Try again and leads on to its camera item`() {
        val c = container(contentWithTwoCameraSigns())
        val vm = ChallengeViewModel(c, ChallengeId(challenge)).held().toLastNext(c)
        refuse("INSERT ON best")
        vm.end { next() }
        assertEquals(StoreFailed, vm.view.value) // never the spinner of a result on its way to the camera item
        assertNull(best(c, challenge))
        accept()
        vm.tryAgain()
        settle { vm.view.value is CameraView.Permission }
        assertTrue(best(c, challenge)!!.quizPassed)
    }

    @Test
    fun `a Final Quest result that cannot be saved is saved by Try again, with its badge`() {
        val c = container()
        val vm = FinalQuestViewModel(c, FinalQuestId(final)).held().toLastNext(c)
        refuse("INSERT ON badges")
        vm.end { next() }
        assertEquals(StoreFailed, vm.view.value)
        accept()
        vm.tryAgain()
        settle { vm.view.value is FinalQuestView.Result }
        assertTrue(best(c, final)!!.completed)
        assertTrue(c.text.t(TextKeys.badge_alpha) in (vm.view.value as FinalQuestView.Result).state.badges.map { it.name })
    }

    @Test
    fun `a result whose run cannot be cleared can still be left, and its run stays`() {
        val c = container()
        val ch = ChallengeViewModel(c, ChallengeId(challenge)).held().toLastNext(c)
        ch.end { next() }
        val fq = FinalQuestViewModel(c, FinalQuestId(final)).held().toLastNext(c)
        fq.end { next() }
        refuse("DELETE ON run")
        for ((id, leave) in listOf<Pair<String, (Nav) -> Unit>>(challenge to { n -> ch.end { leave(n) } }, final to { n -> fq.end { leave(n) } })) {
            var out = 0
            leave(Nav(TestNavHostController(RuntimeEnvironment.getApplication())) { out++ })
            assertEquals(id, 1, out)
            assertEquals(Phase.RESULT, saved(c, id)!!.state.phase)
        }
        val (chView, fqView) = ch.view.value to fq.view.value
        val none = Nav(TestNavHostController(RuntimeEnvironment.getApplication())) {}
        ch.end { again() }
        fq.end { again() }
        ch.end { onContinue(none) }
        fq.end { onCertificate(none) }
        assertEquals(chView to fqView, ch.view.value to fq.view.value)
    }

    @Test
    fun `a practice answer or end that fails leaves the question, and both work again after`() {
        val vm = PracticeRunViewModel(container(), PracticeKind.LESSON, LessonId(lesson)).held()
        settle { vm.view.value is PracticeRunView.WatchPick }
        val question = vm.view.value
        hide("notes")
        vm.end { pick(0) }
        assertEquals(question, vm.view.value)
        show("notes")
        while (true) {
            vm.end { pick(0) }
            val answered = vm.view.value as PracticeRunView.WatchPick
            assertNotNull(answered.state.result)
            if (answered.state.count.n == answered.state.count.total) break
            vm.end { next() }
        }
        val last = vm.view.value
        hide("notes")
        vm.end { next() }
        assertEquals(last, vm.view.value)
        show("notes")
        vm.end { next() }
        assertTrue(vm.view.value is PracticeRunView.End)
    }

    @Test
    fun `each run's address shows the failed screen, with Try again and Home`() {
        Dispatchers.resetMain() // the screens run on the real main thread
        val c = container(contentWithCameraSign("sign-a"))
        val controller = TestNavHostController(RuntimeEnvironment.getApplication()).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
        val nav = Nav(controller) {}
        fun shows(key: TextKey) = rule.waitUntil(10_000) { rule.onAllNodesWithText(c.text.t(key)).fetchSemanticsNodes().isNotEmpty() }
        rule.setContent {
            FslTheme {
                NavHost(controller, startDestination = HomeRoute) {
                    composable<HomeRoute> {}
                    sessionGraph(c, nav)
                }
            }
        }
        hide("run")
        opened.sql("ALTER TABLE best RENAME TO away2")
        val opens = listOf(
            { nav.lesson(LessonId(lesson)) }, { nav.challenge(ChallengeId(challenge)) }, { nav.finalQuest(FinalQuestId(final)) },
            { nav.practiceRun(PracticeKind.SHUFFLE) }, { nav.signCheck(LessonId(lesson)) },
        )
        for (open in opens) {
            rule.runOnUiThread { open() }
            shows(TextKeys.err_generic)
            rule.onNodeWithText(c.text.t(TextKeys.btn_tryagain)).assertIsDisplayed()
            rule.onNodeWithText(c.text.t(TextKeys.btn_tohome)).performClick()
            rule.waitUntil(10_000) { rule.waitForIdle(); controller.currentBackStackEntry?.destination?.hasRoute(HomeRoute::class) == true }
        }
        rule.runOnUiThread { nav.lesson(LessonId(lesson)) }
        shows(TextKeys.err_generic)
        show("run")
        opened.sql("ALTER TABLE away2 RENAME TO best")
        rule.onNodeWithText(c.text.t(TextKeys.btn_tryagain)).performClick()
        shows(TextKeys.btn_start)
    }

    private fun has(c: AppContainer, key: TextKey) = rule.onAllNodesWithText(c.text.t(key)).fetchSemanticsNodes().isNotEmpty()
    private fun shows(c: AppContainer, key: TextKey) = rule.waitUntil(10_000) { has(c, key) }
    private fun tap(c: AppContainer, key: TextKey) = rule.onNodeWithText(c.text.t(key)).performClick()

    /** The real App at [route] with [table] unreadable: the card, never [screen]; a try that fails stays there, one that works opens [screen]. */
    private fun mainScreen(route: Any, table: String, screen: TextKey, c: AppContainer = container()) {
        Dispatchers.resetMain() // the screens run on the real main thread
        runBlocking { c.best.save(final, quizPassed) }
        hide(table)
        rule.setContent { App(c, route) }
        shows(c, TextKeys.err_generic)
        assertEquals("only Home has no way to Home", route != HomeRoute, has(c, TextKeys.btn_tohome))
        tap(c, TextKeys.btn_tryagain)
        shows(c, TextKeys.err_generic)
        assertEquals(false, has(c, screen))
        show(table)
        tap(c, TextKeys.btn_tryagain)
        shows(c, screen)
        assertEquals(false, has(c, TextKeys.err_generic))
        assertEquals(quizPassed, best(c, final))
    }

    @Test
    fun `Home whose results cannot be read opens once they can`() = mainScreen(HomeRoute, "best", TextKeys.s09_title)

    @Test
    fun `a quest map whose runs cannot be read opens once they can`() = mainScreen(CourseRoute("alphabet"), "run", TextKeys.s10_final)

    @Test
    fun `a locked quest map that could not be read still goes Home once it can`() = mainScreen(CourseRoute("health"), "best", TextKeys.s09_title)

    @Test
    fun `Practice whose notes cannot be read opens once they can`() = mainScreen(PracticeRoute, "notes", TextKeys.s36_title)

    @Test
    fun `Progress whose badges cannot be read opens once they can`() = mainScreen(ProgressRoute, "badges", TextKeys.nav_progress)

    @Test
    fun `the certificate whose results cannot be read opens once they can`() = mainScreen(CertificateRoute("alphabet"), "best", TextKeys.s33_title)

    @Test
    fun `a screen opened again shows the card, never what it read before`() {
        Dispatchers.resetMain()
        val c = container()
        rule.setContent { App(c, HomeRoute) }
        shows(c, TextKeys.s09_title)
        tap(c, TextKeys.nav_progress)
        shows(c, TextKeys.nav_settings)
        rule.waitUntil(10_000) { !has(c, TextKeys.s09_title) }
        hide("best")
        tap(c, TextKeys.nav_home)
        shows(c, TextKeys.err_generic)
        assertEquals(false, has(c, TextKeys.s09_title))
    }

    /** The settings file is written beside itself first: a folder in that place, returned here, refuses every save. */
    private fun refuseSettings() = File(RuntimeEnvironment.getApplication().filesDir, "datastore/settings.preferences_pb.tmp").also { check(File(it, "x").mkdirs()) }

    @Test
    fun `a language that cannot be saved is saved by Try again, and Home leaves it as it was`() {
        Dispatchers.resetMain()
        val c = container()
        val file = refuseSettings()
        var opens by mutableStateOf(0)
        rule.setContent { key(opens) { App(c, SettingsRoute) } }
        shows(c, TextKeys.lang_fil)
        tap(c, TextKeys.lang_fil)
        shows(c, TextKeys.err_generic)
        assertEquals(Lang.EN, c.text.lang)
        tap(c, TextKeys.btn_tohome)
        shows(c, TextKeys.s09_title)
        opens++
        shows(c, TextKeys.lang_fil)
        tap(c, TextKeys.lang_fil)
        shows(c, TextKeys.err_generic)
        file.deleteRecursively()
        tap(c, TextKeys.btn_tryagain)
        rule.waitUntil(10_000) { c.text.lang == Lang.FIL }
        shows(c, TextKeys.nav_settings)
        assertEquals("fil", runBlocking { c.settings.get() }?.lang)
    }

    /** The first-open screen [route] refuses the save of a tap on [button]: the card, with no way to a Home that is not open yet; Try again saves it. */
    private fun firstOpen(route: Any, button: TextKey, next: TextKey, c: AppContainer) {
        Dispatchers.resetMain()
        val file = refuseSettings()
        rule.setContent { App(c, route) }
        shows(c, button)
        tap(c, button)
        shows(c, TextKeys.err_generic)
        assertEquals("no Home yet", false, has(c, TextKeys.btn_tohome))
        tap(c, TextKeys.btn_tryagain)
        shows(c, TextKeys.err_generic)
        assertNull("nothing is saved", runBlocking { c.settings.get() })
        assertEquals(Lang.EN, c.text.lang)
        file.deleteRecursively()
        tap(c, TextKeys.btn_tryagain)
        shows(c, next)
        assertEquals(false, has(c, TextKeys.err_generic))
    }

    @Test
    fun `a first language that cannot be saved is saved by Try again, then Welcome opens`() {
        val c = container()
        firstOpen(LanguageRoute, TextKeys.lang_fil, TextKeys.s02_guest, c)
        assertEquals(Lang.FIL, c.text.lang)
        assertEquals("fil", runBlocking { c.settings.get() }?.lang)
    }

    @Test
    fun `Start learning that cannot be saved is saved by Try again, then Home opens`() {
        val c = container()
        firstOpen(WelcomeRoute, TextKeys.s02_guest, TextKeys.s09_title, c)
        assertEquals(true, runBlocking { c.settings.get() }?.firstOpenDone)
    }

    // Room is not on this module's class path, so the statement goes in by reflection.
    private fun Opened.sql(s: String) {
        fun Any.call(name: String): Any = javaClass.getMethod(name).invoke(this)!!
        (db as Any).call("getOpenHelper").call("getWritableDatabase").let { it.javaClass.getMethod("execSQL", String::class.java).invoke(it, s) }
    }
}
