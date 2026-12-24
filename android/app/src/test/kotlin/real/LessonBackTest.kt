package ph.fslquest.app.real

import android.Manifest
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.App
import ph.fslquest.app.AppContainer
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.features.session.LessonView
import ph.fslquest.app.features.session.LessonViewModel
import ph.fslquest.app.features.session.sessionGraph
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.LessonId
import ph.fslquest.core.QuizKind
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.engine.startRun
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.theme.FslTheme

/** System Back inside a lesson (S2-15b, F-186): it leaves with the run kept, so the next open shows the same step. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class LessonBackTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val c = testContainer()
    private val plan = buildPlan(Activity.LESSON, L1, c.content, c.numbers, emptySet(), ReplayRng(0))
    private var left = false

    /** The note and the five sign cards done: the first question is the step. */
    private fun atQuiz(): RunState {
        var s = startRun(plan, NOW)
        repeat(6) { s = advance(plan, s, RunEvent.Next, NOW) }
        return s
    }

    /** Every question right, settled, and on to the summary. */
    private fun atSummary(): RunState {
        var s = atQuiz()
        for (i in 6..10) {
            val q = (plan.steps[i] as Step.Quiz).item
            repeat(if (q.kind == QuizKind.MATCH) q.options.size else 1) { s = advance(plan, s, RunEvent.Answer(true), NOW) }
            if (i < 10) s = advance(plan, s, RunEvent.Next, NOW)
        }
        return advance(plan, settleQuiz(plan, s, null, c.numbers, NOW), RunEvent.Next, NOW)
    }

    /** Opens the lesson as the app's first screen: Back from it leaves the app, which [left] records. */
    private fun open(saved: RunState, shows: String, c: AppContainer = this.c, plan: Plan = this.plan) {
        runBlocking { c.run.save(L1, SavedRun(plan, saved)) }
        rule.setContent {
            val controller = rememberNavController()
            val nav = remember(controller) { Nav(controller) { left = true } }
            FslTheme { NavHost(controller, startDestination = LessonRoute(L1)) { sessionGraph(c, nav) } }
        }
        rule.waitUntil(10_000) { rule.onAllNodesWithText(shows, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun systemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun label(s: Step) = c.content.signs.getValue((s as Step.Quiz).item.options.first()).meaning.en

    @Test
    fun `system back on a quiz question leaves and keeps the run`() {
        open(atQuiz(), shows = label(plan.steps[6]))
        val before = runBlocking { c.run.get(L1) }
        systemBack()
        assertTrue(left)
        assertEquals(before, runBlocking { c.run.get(L1) })
        val again = LessonViewModel(c, LessonId(L1))
        val end = System.currentTimeMillis() + 10_000
        while (again.view.value is LessonView.Loading && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle() // the holder's work, outside any Compose content
            Thread.sleep(5)
        }
        val q = again.view.value as LessonView.WatchPick
        assertEquals(label(plan.steps[6]), q.state.options.first().label)
        assertEquals(1, q.state.count.n)
    }

    @Test
    fun `system back on the summary leaves the lesson`() {
        open(atSummary(), shows = "Lesson 2 · F to J")
        systemBack()
        assertTrue(left)
    }

    @Test
    fun `Back on a camera screen leaves with the run saved at the camera step`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA) // the phone said yes before
        val fake = FakeChecker(emptyList())
        val c = testContainer(checker = { fake }, content = contentWithCameraSign("sign-a"))
        val plan = buildPlan(Activity.LESSON, L1, c.content, c.numbers, cameraSigns(c.content, c.kind), ReplayRng(0))
        val atCamera = startRun(plan, NOW).copy(index = plan.steps.lastIndex, phase = Phase.CAMERA)
        open(atCamera, shows = c.text.t(TextKeys.btn_skip), c, plan)
        rule.onNodeWithText(c.text.t(TextKeys.s16_on)).performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText(c.text.t(TextKeys.btn_start)).fetchSemanticsNodes().isNotEmpty() }
        systemBack()
        assertTrue(left)
        assertEquals(1 to 1, fake.starts to fake.stops)
        val state = runBlocking { c.run.get(L1) }!!.state
        assertEquals(plan.steps.lastIndex to Phase.CAMERA, state.index to state.phase)
    }

    @Test
    fun `an empty or odd lesson extra opens the missing view and writes nothing`() {
        var lesson by mutableStateOf("")
        rule.setContent { key(lesson) { App(c, start = LessonRoute(lesson)) } }
        for (id in listOf("", "a/b?c#%")) {
            lesson = id
            rule.waitForIdle()
            rule.waitUntil(10_000) { rule.onAllNodesWithText(c.text.t(TextKeys.lesson_missing_title)).fetchSemanticsNodes().isNotEmpty() }
            assertNull(runBlocking { c.run.latest() })
        }
    }

    private companion object {
        const val L1 = "lesson-alphabet-1"
    }
}
