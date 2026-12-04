package ph.fslquest.app.features.home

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

/** Shown once on Home, the next time the device is online after a teacher removed the student (FR-76, Q-27).
 *  @param className the class name as typed (FR-20). */
data class RemovedNoticeState(val className: String)

/**
 * SCR-66 Removed from a class (F-37; FR-76; owner, Q-27), the twin of the website's RemovedNoticeSheet: names the class
 * as typed; the student's own lessons, stars and badges are safe; the class results are hidden from the teacher now and
 * erased within 30 days; ask the teacher if it is a mistake (never saying who removed the student). Home opens it once;
 * "OK, got it" ([onOk], also the back gesture or a tap outside) has the focus. [onJoin] opens SCR-50.
 */
@Composable
fun RemovedNoticeSheet(state: RemovedNoticeState, text: Text, onOk: () -> Unit, onJoin: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s66_title), onClose = onOk, actions = {
        Button(text.t(TextKeys.btn_ok), onOk, autofocus = true)
        Button(text.t(TextKeys.s66_join), onJoin, kind = ButtonKind.SECOND, icon = R.drawable.ic_plus)
    }) {
        BasicText(state.className, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        Facts(listOf(
            Fact(R.drawable.ic_star, text.t(TextKeys.s66_safe)),
            Fact(R.drawable.ic_eye_off, text.t(TextKeys.s66_hide)),
            Fact(R.drawable.ic_shield_check, text.t(TextKeys.s63_erase)),
            Fact(R.drawable.ic_message_circle, text.t(TextKeys.s66_ask)),
        ))
        Instruction(R.drawable.ic_info, text.t(TextKeys.s66_ins))
    }
}
