package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.em
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Stars
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Passed: Sign Check opens, with the stars (1 to 3) and the points (FR-55, FR-57); [points] null on a replay, which adds none (FR-56). */
data class QuizPassed(val stars: Int, val points: Int?)

/** The end of a practice set (SCR-37): [cleared] signs left "Review my mistakes" in this run, [left] are still in it. */
data class PracticeEnd(val cleared: Int, val left: Int)

/**
 * @param right the count of right answers is the quiz, never a sign score (FR-52).
 * @param need how many right answers open Sign Check (60%, FR-30).
 * @param passed null: Sign Check stays locked and the quiz can be tried again as often as wanted (FR-31).
 * @param practice the end of a practice set (F-037, F-048): no stars, no points, no Sign Check (FR-69).
 */
data class QuizResultState(val header: Header, val right: Int, val total: Int, val need: Int, val passed: QuizPassed? = null, val practice: PracticeEnd? = null)

/**
 * SCR-15 Quiz result (F-11; FR-30, FR-31, FR-55, FR-57), the twin of the website's QuizResultScreen: under 60% Sign
 * Check stays locked and the quiz can be tried again ([onRetry], [onReview]); 60% or more shows the stars and points
 * and opens Sign Check ([onGo]), or goes on with "Continue" in a lesson with no camera step (FR-48). A replay shows no
 * points line (FR-56). The count of right answers is the quiz, not a sign score. The end of a practice set (SCR-37)
 * shows only the count, the signs that left the mistakes, and the way back to Practice ([onPracticeList], FR-69).
 */
@Composable
fun QuizResultScreen(
    state: QuizResultState,
    text: Text,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onReview: () -> Unit,
    onGo: () -> Unit,
    onPracticeList: (() -> Unit)? = null,
) {
    val passed = state.passed
    val practice = state.practice
    val score = text.t(TextKeys.s15a_title, Slots.right to state.right, Slots.total to state.total)
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = {
            if (practice != null) Mascot(pose = BaoPose.hooray)
            else if (passed != null) Mascot(pose = BaoPose.hooray, line = text.t(TextKeys.s15b_bubble))
            else Mascot(pose = BaoPose.almost, line = text.t(TextKeys.s15a_bubble))
        }) {
            if (practice != null) {
                Heading(text.t(TextKeys.s37_done), Tokens.text3xl)
                BasicText(score, style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
                InlineStatus(R.drawable.ic_check, text.t(TextKeys.s37_cleared, Slots.n to practice.cleared), tone = Tone.RIGHT)
                Instruction(R.drawable.ic_rotate_ccw, text.t(TextKeys.s37_ins))
                ActionRow { Button(text.t(TextKeys.s37_back), { onPracticeList?.invoke() }, kind = ButtonKind.GO, icon = R.drawable.ic_rotate_ccw) }
            } else if (passed != null) {
                Heading(score, Tokens.text3xl)
                Stars(passed.stars, text.t(listOf(TextKeys.stars_1, TextKeys.stars_2, TextKeys.stars_3)[passed.stars - 1]), big = true)
                passed.points?.let { Facts(listOf(Fact(R.drawable.ic_sparkles, text.t(TextKeys.s15b_points, Slots.points to it))), big = true) }
                if (state.header.noCamera) {
                    InlineStatus(R.drawable.ic_check, text.t(TextKeys.s15c_open), tone = Tone.RIGHT)
                    Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s15c_ins))
                    ActionRow { Button(text.t(TextKeys.btn_continue), onGo, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
                } else {
                    InlineStatus(R.drawable.ic_lock_open, text.t(TextKeys.s15b_open), tone = Tone.RIGHT)
                    Instruction(R.drawable.ic_camera, text.t(TextKeys.s15b_ins))
                    ActionRow { Button(text.t(TextKeys.s15b_go), onGo, kind = ButtonKind.GO, icon = R.drawable.ic_camera) }
                }
            } else {
                // Under 60%: a kind heading first, the score under it, smaller (OS-7; the gate FR-30 is unchanged).
                Heading(text.t(TextKeys.s15a_head), Tokens.text3xl)
                BasicText(score, style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
                BasicText(text.t(TextKeys.s15_need, Slots.need to state.need, Slots.total to state.total), style = LocalType.current.body)
                InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s15a_locked), tone = Tone.LOCKED)
                Instruction(R.drawable.ic_rotate_ccw, text.t(TextKeys.s15a_ins))
                ActionRow {
                    Button(text.t(TextKeys.s15a_retry), onRetry, kind = ButtonKind.GO, icon = R.drawable.ic_rotate_ccw)
                    Button(text.t(TextKeys.s15a_review), onReview, kind = ButtonKind.SECOND, icon = R.drawable.ic_book_open)
                }
            }
        }
    }
}
