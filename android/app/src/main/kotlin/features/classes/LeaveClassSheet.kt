package ph.fslquest.app.features.classes

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** @param className the class name as typed (FR-20). */
data class LeaveClassState(val className: String)

/**
 * SCR-63 Leave a class (F-25; FR-80), the twin of the website's LeaveClassSheet: the teacher stops seeing the class
 * results at once, the server erases them within 30 days, class lessons not finished go away, the student's own
 * progress stays. "Stay in class" ([onStay], also the back gesture or a tap outside) is the main button and has the
 * focus. [onLeave] needs internet: offline the class page has it off (SCR-53).
 */
@Composable
fun LeaveClassSheet(state: LeaveClassState, text: Text, onStay: () -> Unit, onLeave: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s63_title), onClose = onStay, actions = {
        Button(text.t(TextKeys.s63_stay), onStay, autofocus = true)
        Button(text.t(TextKeys.s53_leave), onLeave, kind = ButtonKind.WARN, icon = R.drawable.ic_log_out)
    }) {
        BasicText(state.className, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        Facts(listOf(
            Fact(R.drawable.ic_eye_off, text.t(TextKeys.s63_hide)),
            Fact(R.drawable.ic_shield_check, text.t(TextKeys.s63_erase)),
            Fact(R.drawable.ic_book_open, text.t(TextKeys.s63_lessons)),
            Fact(R.drawable.ic_star, text.t(TextKeys.s63_keep)),
            Fact(R.drawable.ic_key_round, text.t(TextKeys.s63_back)),
        ))
        Instruction(R.drawable.ic_log_out, text.t(TextKeys.s63_ins))
    }
}
