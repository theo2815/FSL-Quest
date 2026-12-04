package ph.fslquest.app.features.classes

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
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
 * What a "Report a camera miss" flag sends, and whether it is saved (FR-110).
 * @param sign the sign the camera checked. @param work the class work's title as typed (FR-20). @param item the item's
 *   number in that work. @param saved the flag is saved and waits for internet; before that, the student is asked.
 */
data class CameraWrongState(val sign: TextKey, val work: String, val item: Int, val saved: Boolean = false)

/**
 * SCR-60 "Report a camera miss" (F-30; FR-110), the twin of the website's CameraWrongSheet: says that only the name, the
 * sign and the item are sent, never a video or a picture; the camera never kept one. Offline the flag is saved and
 * waits, and the saved sheet names the item. Its host screen opens it; the safe choice has the focus. No character.
 * [onSend] saves it now, sent when online; [onClose] is Cancel, "OK, got it", the back gesture or a tap outside.
 */
@Composable
fun CameraWrongSheet(state: CameraWrongState, text: Text, onSend: () -> Unit, onClose: () -> Unit) {
    val body = LocalType.current.body
    val item = text.t(TextKeys.s60_item, Slots.work to state.work, Slots.n to state.item)
    if (state.saved) {
        Sheet(open = true, title = text.t(TextKeys.s60b_title), onClose = onClose, actions = {
            Button(text.t(TextKeys.btn_ok), onClose, autofocus = true)
        }) {
            BasicText(item, style = body.copy(fontWeight = Tokens.weightStrong))
            InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s60b_wait), tone = Tone.OFFLINE, status = ChipStatus.WAITING.mark)
            BasicText(text.t(TextKeys.s60b_msg), style = body)
            Instruction(R.drawable.ic_check, text.t(TextKeys.s60b_ins))
        }
    } else {
        Sheet(open = true, title = text.t(TextKeys.s57_flag), onClose = onClose, actions = {
            Button(text.t(TextKeys.s60_send), onSend, icon = R.drawable.ic_flag)
            Button(text.t(TextKeys.btn_cancel), onClose, kind = ButtonKind.QUIET, autofocus = true)
        }) {
            BasicText(text.t(TextKeys.s60_msg), style = body)
            BasicText(text.t(TextKeys.s60_only), style = body.copy(fontWeight = Tokens.weightStrong))
            Facts(listOf(
                Fact(R.drawable.ic_user, text.t(TextKeys.s60_name)),
                Fact(R.drawable.ic_type, text.t(TextKeys.s60_sign, Slots.sign to text.t(state.sign))),
                Fact(R.drawable.ic_list_checks, item),
            ))
            InlineStatus(R.drawable.ic_camera_off, text.t(TextKeys.s60_novideo), status = ChipStatus.CAMERA_OFF.mark)
            Instruction(R.drawable.ic_flag, text.t(TextKeys.s60_ins))
        }
    }
}
