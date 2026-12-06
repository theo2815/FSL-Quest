package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import ph.fslquest.app.features.session.ChallengeOutcome
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.challengeBubble
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Run
import ph.fslquest.app.features.session.count
import ph.fslquest.app.features.session.countdown
import ph.fslquest.app.features.session.handInLine
import ph.fslquest.app.features.session.skipKeys
import ph.fslquest.app.features.session.withBao
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ChipStatus

/** The lesson screens' header, the same as the website's session/main.test.ts: the exam countdown (FR-98), the count
 *  line of each run, no character while an exam runs, and the words of
 *  "Skip for now" in a run; and Bao's line on a Challenge result. */
class SessionTest {
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    @Test
    fun `the countdown reads its seconds, and from one minute left it is the last minute`() {
        for ((left, words, status) in listOf(
            Triple(760, "12:40 left", ChipStatus.TIME_LEFT),
            Triple(61, "1:01 left", ChipStatus.TIME_LEFT),
            Triple(60, "Last minute: 1:00", ChipStatus.LAST_MINUTE),
            Triple(0, "Last minute: 0:00", ChipStatus.LAST_MINUTE),
            Triple(5400, "90:00 left", ChipStatus.TIME_LEFT),
        )) assertEquals("$left s", status to words, text.countdown(left))
    }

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
}
