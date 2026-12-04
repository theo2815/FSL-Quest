package ph.fslquest.app.features.classes

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar

/** @param className the class name as the teacher typed it, never translated (FR-20, FR-79). @param teacher (FR-79). */
data class JoinConfirmState(val className: String, val teacher: String)

/**
 * SCR-51 Check before you join (F-24; FR-79, FR-105, NFR-15, RA 10173), the twin of the website's JoinConfirmScreen:
 * the class, the teacher, and who sees what, before "Join". [onCancel] means not joined.
 */
@Composable
fun JoinConfirmScreen(state: JoinConfirmState, text: Text, onBack: () -> Unit, onJoin: () -> Unit, onCancel: () -> Unit) {
    AppFrame(top = { TopBar(text.t(TextKeys.btn_join), exit = Exit(false, text.t(TextKeys.btn_back), onBack)) }) {
        CardScreen {
            Title(text.t(TextKeys.s51_title))
            Facts(listOf(
                Fact(R.drawable.ic_users, state.className, text.t(TextKeys.s51_class_h)),
                Fact(R.drawable.ic_graduation_cap, state.teacher, text.t(TextKeys.s51_teacher_h)),
            ))
            Subtitle(text.t(TextKeys.s51_see))
            Facts(listOf(
                Fact(R.drawable.ic_eye, text.t(TextKeys.s51_t), text.t(TextKeys.s51_t_h)),
                Fact(R.drawable.ic_trophy, text.t(TextKeys.s51_c), text.t(TextKeys.s51_c_h)),
                Fact(R.drawable.ic_log_out, text.t(TextKeys.s51_leave)),
            ))
            Instruction(R.drawable.ic_users, text.t(TextKeys.s51_ins))
            ActionRow {
                Button(text.t(TextKeys.btn_joinnow), onJoin, kind = ButtonKind.GO, icon = R.drawable.ic_check)
                Button(text.t(TextKeys.btn_cancel), onCancel, kind = ButtonKind.QUIET)
            }
        }
    }
}
