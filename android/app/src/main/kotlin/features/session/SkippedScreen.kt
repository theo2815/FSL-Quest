package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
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
import ph.fslquest.ui.theme.Tokens

/** @param lesson the lesson's number, as in "Lesson 1: Completed". */
data class SkippedState(val header: Header, val lesson: Int)

/**
 * SCR-23 After "Skip for now" (F-13; FR-32), the twin of the website's SkippedScreen: the lesson counts as Completed,
 * not Mastered; the next lesson still opens, and Sign Check can be done later from the quest map or Practice. The camera
 * is off; not a camera step. [onContinue] opens the lesson summary.
 */
@Composable
fun SkippedScreen(state: SkippedState, text: Text, onClose: () -> Unit, onContinue: () -> Unit) {
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = { Mascot(pose = BaoPose.skip, line = text.t(TextKeys.s23_bubble)) }) {
            Heading(text.t(TextKeys.s23_title), Tokens.text2xl)
            InlineStatus(R.drawable.ic_circle_check, text.t(TextKeys.s23_status, Slots.n to state.lesson))
            Facts(listOf(Fact(R.drawable.ic_star, text.t(TextKeys.s23_msg)), Fact(R.drawable.ic_map, text.t(TextKeys.s23_later))))
            Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s23_ins))
            ActionRow { Button(text.t(TextKeys.btn_continue), onContinue, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
        }
    }
}
