package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.CameraProblem
import ph.fslquest.app.features.session.CameraProblemScreen
import ph.fslquest.app.features.session.CameraProblemState
import ph.fslquest.app.features.session.CheckerLoadingScreen
import ph.fslquest.app.features.session.CheckerLoadingState
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.features.session.Timer
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.ui.theme.FslTheme

/** The camera problem and loading failure screens of Sign Check (S3-23c). No camera and no clock: each state is given. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class CameraProblemAndLoadingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val lesson = Header(typed = "Lesson")

    @Test
    fun `FR-45 checker loading screen shows load, tooOld and stopped messages`() {
        var state by mutableStateOf(CheckerLoadingState(lesson, CheckerFailure.LOAD))
        showLoading { state }
        for ((failure, key) in listOf(CheckerFailure.LOAD to TextKeys.s18b_failed_load, CheckerFailure.STOPPED to TextKeys.s18b_failed_stopped)) {
            rule.runOnIdle { state = CheckerLoadingState(lesson, failure) }
            shown(listOf(TextKeys.s18b_title, key, TextKeys.s18b_msg, TextKeys.s18b_ins, TextKeys.btn_tryagain, TextKeys.btn_skip))
        }
        rule.runOnIdle { state = CheckerLoadingState(lesson, CheckerFailure.TOO_OLD) }
        shown(listOf(TextKeys.s18b_failed_tooold_phone, TextKeys.cam_skiponly, TextKeys.btn_skip))
        gone(TextKeys.btn_tryagain)
    }

    @Test
    fun `checker loading screen with failure null shows getting ready with Camera on and Skip`() {
        showLoading { CheckerLoadingState(lesson, failure = null) }
        // The camera frame and the heading both say it.
        rule.onAllNodesWithText(text.t(TextKeys.s18a_title), useUnmergedTree = true).assertCountEquals(2)[1].performScrollTo().assertIsDisplayed()
        shown(listOf(TextKeys.cam_on, TextKeys.s18a_device, TextKeys.btn_skip))
    }

    @Test
    fun `FR-46 camera problem screen shows phone missing, inUse and blocked messages`() {
        var state by mutableStateOf(CameraProblemState(lesson, CameraProblem.MISSING))
        showProblem { state }
        shown(listOf(TextKeys.s17b_msg_phone, TextKeys.cam_skiponly, TextKeys.btn_tryagain, TextKeys.btn_skip))
        gone(TextKeys.s17b_msg)
        rule.runOnIdle { state = CameraProblemState(lesson, CameraProblem.IN_USE) }
        shown(listOf(TextKeys.s17c_title, TextKeys.s17b_msg_inuse, TextKeys.s22_ins, TextKeys.btn_tryagain, TextKeys.btn_skip))
        rule.runOnIdle { state = CameraProblemState(lesson, CameraProblem.BLOCKED) }
        shown(listOf(TextKeys.s17a_title, TextKeys.s17b_msg_blocked, TextKeys.s17d_ins, TextKeys.btn_tryagain, TextKeys.btn_skip))
        gone(TextKeys.cam_skiponly)
    }

    @Test
    fun `camera problem screen in exam keeps timer line and Skip`() {
        val exam = Header(typed = "Alphabet Check 1", run = Run.EXAM, timer = Timer(665, 900))
        showProblem { CameraProblemState(exam, CameraProblem.IN_USE) }
        shown(listOf(TextKeys.s56d_timer, TextKeys.s56_skipsub))
    }

    private fun showLoading(state: () -> CheckerLoadingState) =
        rule.setContent { FslTheme { CheckerLoadingScreen(state(), text, onClose = {}, onTryAgain = {}, onSkip = {}) } }

    private fun showProblem(state: () -> CameraProblemState) {
        val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText()) // the exam's clock reads them
        rule.setContent {
            FslTheme { CompositionLocalProvider(LocalNumbers provides numbers) { CameraProblemScreen(state(), text, onClose = {}, onTryAgain = {}, onSkip = {}) } }
        }
    }

    private fun shown(keys: List<TextKey>) {
        for (key in keys) rule.onNodeWithText(text.t(key), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    private fun gone(key: TextKey) {
        rule.onAllNodesWithText(text.t(key), useUnmergedTree = true).assertCountEquals(0)
    }
}
