package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.ChallengeOutcome
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.challengeBubble
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.features.session.SignMissedScreen
import ph.fslquest.app.features.session.SignMissedState
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.features.session.count
import ph.fslquest.app.features.session.countdown
import ph.fslquest.app.features.session.handInLine
import ph.fslquest.app.features.session.skipKeys
import ph.fslquest.app.features.session.withBao
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.SignId
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.theme.FslTheme

/** The lesson screens' header, the same as the website's session/main.test.ts: the exam countdown (FR-98), the count
 *  line of each run, no character while an exam runs, and the words of
 *  "Skip for now" in a run; Bao's line on a Challenge result; and the missed-sign line's tries from numbers.json. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class SessionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    @Test
    fun `the countdown reads its seconds, and from one minute left it is the last minute`() {
        for ((left, words, status) in listOf(
            Triple(760, "12:40 left", ChipStatus.TIME_LEFT),
            Triple(61, "1:01 left", ChipStatus.TIME_LEFT),
            Triple(60, "Last minute: 1:00", ChipStatus.LAST_MINUTE),
            Triple(0, "Last minute: 0:00", ChipStatus.LAST_MINUTE),
            Triple(5400, "90:00 left", ChipStatus.TIME_LEFT),
        )) assertEquals("$left s", status to words, text.countdown(left, numbers()))
        // Another last minute in the file moves the change, so a 60 typed into the screen would fail.
        val numbers = numbers().let { it.copy(limits = it.limits.copy(lastMinuteSeconds = 30)) }
        assertEquals(ChipStatus.TIME_LEFT to "0:31 left", text.countdown(31, numbers))
        assertEquals(ChipStatus.LAST_MINUTE to "Last minute: 0:30", text.countdown(30, numbers))
    }

    private fun numbers() = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())

    @Test
    fun `a lesson counts its own way, a run counts items, practice counts signs`() {
        val n = Count(2, 5)
        assertEquals(text.t(TextKeys.s13_count, "n" to 2, "total" to 5), text.count(Header(TextKeys.s10_l1), TextKeys.s13_count, n))
        assertEquals(text.t(TextKeys.fq_count, "n" to 2, "total" to 5), text.count(Header(TextKeys.s10_l1, run = Run.EXAM), TextKeys.s13_count, n))
        assertEquals(text.t(TextKeys.s37_count, "n" to 2, "total" to 5), text.count(Header(TextKeys.s10_l1, run = Run.PRACTICE), TextKeys.s13_count, n))
    }

    @Test
    fun `the character shows in a lesson, a Challenge, a Final Quest and practice, never in an exam or a redo`() {
        for (run in listOf(null, Run.CHALLENGE, Run.FINAL, Run.PRACTICE)) assertEquals(true, withBao(Header(TextKeys.s10_l1, run = run)))
        for (run in listOf(Run.EXAM, Run.REDO)) assertEquals(false, withBao(Header(TextKeys.s10_l1, run = run)))
    }

    @Test
    fun `a Final Quest says first that a skip counts as not passed, an exam and a redo say how a skip is saved`() {
        for (run in listOf(null, Run.CHALLENGE, Run.PRACTICE)) assertEquals("$run", null to null, skipKeys(run))
        assertEquals(TextKeys.s30_skipsub to TextKeys.s30_note, skipKeys(Run.FINAL))
        assertEquals(TextKeys.s56_skipsub to null, skipKeys(Run.EXAM))
        assertEquals(TextKeys.s62_skipsub to null, skipKeys(Run.REDO))
    }

    @Test
    fun `a Challenge not completed says "So close!", and a softer line on a close call`() {
        // Whether it is a close call is core's closeCall (shared/rules/close-call.json); the screen holds no threshold.
        assertEquals(TextKeys.s28a_bubble, challengeBubble(ChallengeOutcome.MASTERED, close = false))
        assertEquals(TextKeys.s28b_bubble, challengeBubble(ChallengeOutcome.COMPLETED, close = false))
        assertEquals(TextKeys.s15a_bubble, challengeBubble(ChallengeOutcome.NOT_COMPLETED, close = false))
        assertEquals(TextKeys.bao_s28c, challengeBubble(ChallengeOutcome.NOT_COMPLETED, close = true))
    }

    @Test
    fun `a completed challenge with no camera step has no camera bubble`() {
        assertEquals(TextKeys.s28a_bubble, challengeBubble(ChallengeOutcome.COMPLETED, close = false, noCamera = true))
    }

    @Test
    fun `the hand-in confirm counts the items with no answer yet`() {
        assertEquals("Not answered: 3 of 10 items.", text.handInLine(3, 10))
        assertEquals("Every item has an answer.", text.handInLine(0, 10))
    }

    @Test
    fun `the missed-sign line shows the number of more tries from the numbers file`() {
        val file = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
        // Another number than the file's 3, so a 3 typed into the screen would fail.
        val numbers = file.copy(tries = file.tries.copy(more = file.tries.more + 4))
        val state = SignMissedState(Header(TextKeys.s10_l1, cameraOff = true), Count(1, 3), SignRef(SignId("sign-a"), text.t(TextKeys.letter_a)), miss = null)
        rule.setContent { CompositionLocalProvider(LocalNumbers provides numbers) { FslTheme { SignMissedScreen(state, text, {}, {}, {}) } } }
        assertEquals(1, rule.onAllNodesWithText(text.t(TextKeys.s22b_msg, Slots.n to numbers.tries.more)).fetchSemanticsNodes().size)
    }
}
