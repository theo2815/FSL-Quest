package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param name the student's first and last name (FR-06).
 * @param offline removing changes the server, so "Remove" is off and says why (FR-125).
 */
data class RemoveStudentState(val name: String, val offline: Boolean = false)

/**
 * SCR-76 Remove a student (F-37; FR-76, FR-125, Q-15, Q-27), the twin of the website's RemoveStudentSheet: the teacher
 * stops seeing their class results at once, the server erases them within 30 days, the student keeps their own
 * progress and sees a notice once. "Keep in class" ([onKeep], also the back gesture or a tap outside) is the main button
 * and has the focus; "Remove" is the second, warm button, off while offline.
 */
@Composable
fun RemoveStudentSheet(state: RemoveStudentState, text: Text, onKeep: () -> Unit, onRemove: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s76_title), onClose = onKeep, actions = {
        Button(text.t(TextKeys.s76_keepbtn), onKeep, autofocus = true)
        Button(text.t(TextKeys.btn_remove), onRemove, kind = ButtonKind.WARN, icon = R.drawable.ic_user_minus, off = state.offline)
    }) {
        BasicText(state.name, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        if (state.offline) {
            InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s76b_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
        } else {
            Facts(listOf(
                Fact(R.drawable.ic_eye_off, text.t(TextKeys.s76_hide)),
                Fact(R.drawable.ic_shield_check, text.t(TextKeys.s76_erase)),
                Fact(R.drawable.ic_star, text.t(TextKeys.s76_keep)),
                Fact(R.drawable.ic_info, text.t(TextKeys.s76_notice)),
                Fact(R.drawable.ic_key_round, text.t(TextKeys.s76_back)),
            ))
        }
        Instruction(
            if (state.offline) R.drawable.ic_wifi_off else R.drawable.ic_user_minus,
            text.t(if (state.offline) TextKeys.s76b_ins else TextKeys.s76_ins),
        )
    }
}
