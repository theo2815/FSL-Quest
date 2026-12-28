package ph.fslquest.app.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.CameraOutcome
import ph.fslquest.app.features.session.CameraRun
import ph.fslquest.app.features.session.CameraScreen
import ph.fslquest.app.features.session.CameraScreens
import ph.fslquest.app.features.session.CameraViewArgs
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.cameraView
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.real.NOW
import ph.fslquest.app.real.realContent
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.Step
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.Hand
import ph.fslquest.signcheck.HandFrame
import ph.fslquest.signcheck.Judge
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.ScriptedChecker
import ph.fslquest.signcheck.SignChecker
import ph.fslquest.signcheck.TryRunner
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.Tokens

/** The camera step of J and Z, the letters that move (SC-ALPHABET-2; FR-45, FR-47, FR-52): the real screens, camera run, try
 *  runner and judge, with the made hands of shared/rules/signcheck/v3/move-synthetic.json in place of the camera. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MovingLettersTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
    private val made = JSONObject(File("../../shared/rules/signcheck/v3/move-synthetic.json").readText())
    private val signs = Judge.checkerFrom(made.getJSONObject("checker").toString()).signs

    private fun <T> JSONArray.all(of: JSONArray.(Int) -> T) = List(length()) { of(it) }

    private fun frames(case: String): List<HandFrame> {
        val input = made.getJSONArray("examples").all { getJSONObject(it) }.single { it.getString("name") == case }.getJSONObject("input")
        return input.getJSONArray("frames").all { getJSONObject(it) }.map { f ->
            val hands = f.getJSONArray("hands").all { getJSONObject(it) }.map { h ->
                Hand(h.getString("side"), h.getJSONArray("points").all { getJSONArray(it).all { i -> getDouble(i) } })
            }
            HandFrame(f.getDouble("t"), f.getDouble("light"), f.optDouble("aspect", 1.0), hands)
        }
    }

    private var signed = emptyList<HandFrame>() // what the camera sees in the next try, five frames a poll
    private var polls = 0
    private var go = CompletableDeferred<Unit>() // a try waits here, so its screen can be looked at
    private val outcomes = mutableListOf<CameraOutcome>()
    private val run = CameraRun({
        object : SignChecker by ScriptedChecker(emptyList()) {
            override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer {
                polls = 0
                lateinit var runner: TryRunner
                runner = TryRunner(signs, numbers.signCheck) {
                    go.await()
                    signed.drop(5 * polls++).take(5).forEach(runner::offer)
                    yield()
                }
                return runner.run(sign.v, windowMs, { true }, { false })
            }
        }
    }, numbers, Activity.LESSON, MainScope(), emptyFlow()) { outcomes += it }

    @Test fun `FR-47 J is checked in the live try by its move`() = stepOf("j", "Letter J", "lesson-alphabet-2", "v3-move-holding-still-does-not-match", "v3-move-matches-at-15-a-second")
    @Test fun `FR-47 Z is checked in the live try by its move`() = stepOf("z", "Letter Z", "lesson-alphabet-6", "v3-move-holding-still-does-not-match", "v3-move-the-other-sign-matches-its-own")

    private fun stepOf(letter: String, word: String, lesson: String, still: String, moving: String) {
        val id = SignId("sign-$letter")
        val slot = Slots.sign to word
        val content = realContent()
        assertTrue("the build asks for it with the camera", content.camera.any { it.sign == id })
        val plan = Plan("lesson", Activity.LESSON, listOf(Step.Camera(listOf(id))))
        val state = RunState(1, 0, Phase.CAMERA, emptyList(), 0, 0, NOW)
        rule.setContent {
            val screen by run.screen.collectAsState()
            FslTheme(paused = true) {
                CompositionLocalProvider(LocalNumbers provides numbers) {
                    Box(Modifier.fillMaxSize().background(Tokens.cBg).testTag("entry")) {
                        val view = screen?.let { cameraView(CameraViewArgs(run, content, plan, state, Header(typed = content.lessons.getValue(LessonId(lesson)).name["en"], part = 2), text, numbers)) }
                        if (view != null) CameraScreens(view, run, text, onClose = {})
                    }
                }
            }
        }

        // Ready: the letter's own photo, not the grey box, whose words would be a text.
        rule.runOnIdle { run.begin(listOf(id)); run.allow() }
        rule.onNodeWithContentDescription(text.t(TextKeys.s19_demo, slot)).assertIsDisplayed()
        rule.onNodeWithText(text.t(TextKeys.s19_demo, slot), useUnmergedTree = true).assertDoesNotExist()
        skipIsThere()
        save("ready-$letter")

        // A hand held still waits the whole window, and is told to make the move, never to hold.
        signed = frames(still)
        rule.runOnIdle { run.startTry() }
        rule.onNodeWithText(text.t(TextKeys.s20_now, slot), useUnmergedTree = true).assertExists()
        for (word in listOf("hold", "still")) rule.onAllNodes(hasText(word, substring = true, ignoreCase = true), useUnmergedTree = true).assertCountEquals(0)
        skipIsThere()
        save("signing-$letter")
        rule.runOnIdle { go.complete(Unit) }
        rule.waitForIdle()
        assertEquals(MissHint.MAKE_THE_MOVE, (run.screen.value as CameraScreen.Missed).hint)
        assertEquals("the whole window", numbers.signCheck.tryWindowSeconds * 4, polls)
        skipIsThere()
        save("missed-$letter")

        // The move passes as soon as it is made.
        signed = frames(moving)
        rule.runOnIdle { run.tryAgain() }
        rule.waitForIdle()
        assertEquals(CameraScreen.Passed(0), run.screen.value)
        assertTrue("passed at poll $polls", polls <= signed.size / 5 + 1)

        // Skip for now ends the step in the middle of a try.
        go = CompletableDeferred()
        rule.runOnIdle { run.begin(listOf(id)) }
        rule.runOnIdle { run.startTry() }
        rule.waitForIdle()
        assertTrue("${run.screen.value}", run.screen.value is CameraScreen.Signing)
        skip().performClick()
        rule.waitForIdle()
        assertEquals(listOf(CameraOutcome.Missed(id, 1), CameraOutcome.Passed(id, 2), CameraOutcome.Skipped, CameraOutcome.ItemOver), outcomes)
    }

    private fun skip() = rule.onNodeWithText(text.t(TextKeys.btn_skip))

    private fun skipIsThere() {
        skip().assertIsDisplayed() // in view with no scroll
    }

    /** With REVIEW=<task> set, each look goes into review/<task>/android/, as the gallery's pictures. */
    private fun save(name: String) {
        val task = System.getenv("REVIEW").orEmpty().ifEmpty { return }
        val dir = File("../../review/$task/android").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { rule.onNodeWithTag("entry", useUnmergedTree = true).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
