package ph.fslquest.app.features.account

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType

/** @param waiting results not backed up yet (FR-09, FR-126). Above 0 the warning comes first: wait for internet is the main button. */
data class LogOutState(val waiting: Int)

/**
 * SCR-39 Log out (F-07; FR-09), the twin of the website's LogOutSheet: when everything is backed up, a plain confirm.
 * When results are still waiting, the warning comes first and the main button keeps them: wait for internet. The safe
 * choice has the focus. [onStay] is Cancel or "Wait for internet", also the back gesture or a tap outside.
 */
@Composable
fun LogOutSheet(state: LogOutState, text: Text, onLogOut: () -> Unit, onStay: () -> Unit) {
    val body = LocalType.current.body
    if (state.waiting > 0) {
        Sheet(open = true, title = text.t(TextKeys.s39c_title, Slots.n to state.waiting), onClose = onStay, actions = {
            Button(text.t(TextKeys.s39c_wait), onStay, icon = R.drawable.ic_refresh_cw, autofocus = true)
            Button(text.t(TextKeys.s39c_anyway), onLogOut, kind = ButtonKind.WARN, icon = R.drawable.ic_log_out)
        }) {
            InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s39c_why), status = ChipStatus.WAITING.mark)
            BasicText(text.t(TextKeys.s39c_lose), style = body)
            Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s39c_ins))
        }
    } else {
        Sheet(open = true, title = text.t(TextKeys.s39b_title), onClose = onStay, actions = {
            Button(text.t(TextKeys.s39_logout), onLogOut, icon = R.drawable.ic_log_out)
            Button(text.t(TextKeys.btn_cancel), onStay, kind = ButtonKind.QUIET, autofocus = true)
        }) {
            InlineStatus(R.drawable.ic_cloud_check, text.t(TextKeys.s39b_safe), tone = Tone.RIGHT, status = ChipStatus.BACKED_UP.mark)
            BasicText(text.t(TextKeys.s39b_more), style = body)
            Instruction(R.drawable.ic_log_out, text.t(TextKeys.s39b_ins))
        }
    }
}
