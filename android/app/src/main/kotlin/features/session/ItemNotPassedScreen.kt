package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param count which item of the run.
 * @param sign the sign of the item, to practise after the run (FR-41: only the sign that was asked).
 * @param tip the FSL reviewer's tip for the sign; null until the reviewer has written it, and then no tip row shows.
 */
data class ItemNotPassedState(val header: Header, val count: Count, val sign: TextKey, val tip: TextKey? = null)

/**
 * SCR-30 "On to the next item" (F-16; FR-44, FR-52), the twin of the website's ItemNotPassedScreen: in a Final Quest all
 * 3 tries of a camera item are used, so the item is not passed and the run moves on ([onNext]); no demo replay. The
 * camera is off, so this is not a camera step. The miss is about the sign, in the warm miss colour with an icon and
 * words, and gives the sign's tip once the FSL reviewer has written it. A result, not a camera step: no "Camera off"
 * chip. In an exam (SCR-56c) there is no tip and no character: it says the camera can be flagged after handing in
 * (FR-101, FR-110).
 */
@Composable
fun ItemNotPassedScreen(state: ItemNotPassedState, text: Text, onClose: () -> Unit, onNext: () -> Unit) {
    val header = state.header
    AppFrame(top = { SessionTop(header.copy(cameraOff = false), text, onClose) }) {
        FocusScreen(head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) }) {
            Heading(text.t(TextKeys.s30b_title), Tokens.text2xl)
            InlineStatus(R.drawable.ic_x, text.t(TextKeys.s30b_status, Slots.n to state.count.n), tone = Tone.MISS)
            if (header.run == Run.EXAM) {
                BasicText(text.t(TextKeys.s56c_msg), style = LocalType.current.body)
                Note(text.t(TextKeys.s56c_flag))
            } else {
                BasicText(text.t(TextKeys.s30b_msg, Slots.sign to text.t(state.sign)), style = LocalType.current.body)
                state.tip?.let { Note(text.t(it), kind = NoteKind.MISTAKE, head = text.t(TextKeys.s22_tip)) }
            }
            if (withBao(header)) Mascot(line = text.t(TextKeys.s30b_bubble))
            Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s30b_ins))
            ActionRow { Button(text.t(TextKeys.btn_next), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
        }
    }
}
