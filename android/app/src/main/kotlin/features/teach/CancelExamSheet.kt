package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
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

/** The students an exam's cancelling affects: handed in, and taking it now. */
data class Taking(val done: Int, val now: Int)

/**
 * @param title the exam's name, as typed (FR-20).
 * @param offline cancelling changes the server, so "Cancel exam" is off and says why (FR-125).
 * @param counts the students it affects, when known (online).
 */
data class CancelExamState(val title: String, val offline: Boolean = false, val counts: Taking? = null)

/**
 * SCR-84 Cancel an exam (F-42; FR-125, FR-130), the twin of the website's CancelExamSheet: no student can start it after
 * this, results already handed in are kept, students see Cancelled. "Keep exam" ([onKeep], also the back gesture or a
 * tap outside) is the main button and has the focus; "Cancel exam" is the second, warm button, off while offline.
 */
@Composable
fun CancelExamSheet(state: CancelExamState, text: Text, onKeep: () -> Unit, onCancelExam: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s84_title), onClose = onKeep, actions = {
        Button(text.t(TextKeys.s84_keepbtn), onKeep, autofocus = true)
        Button(text.t(TextKeys.s83c_cancel), onCancelExam, kind = ButtonKind.WARN, icon = R.drawable.ic_x, off = state.offline)
    }) {
        BasicText(state.title, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        if (state.offline) {
            InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s84b_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
        } else {
            Facts(listOfNotNull(
                Fact(R.drawable.ic_lock, text.t(TextKeys.s84_nostart)),
                Fact(R.drawable.ic_shield_check, text.t(TextKeys.s84_keep)),
                Fact(R.drawable.ic_info, text.t(TextKeys.s84_see)),
                state.counts?.let { Fact(R.drawable.ic_users, text.t(TextKeys.s84_counts, Slots.done to it.done, Slots.now to it.now)) },
            ))
        }
        Instruction(
            if (state.offline) R.drawable.ic_wifi_off else R.drawable.ic_x,
            text.t(if (state.offline) TextKeys.s84b_ins else TextKeys.s84_ins),
        )
    }
}
