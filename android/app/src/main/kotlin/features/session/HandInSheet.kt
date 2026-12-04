package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Note
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** @param unanswered the exam's items with no answer yet, of [total] (FR-98). */
data class HandInState(val unanswered: Int, val total: Int)

/**
 * SCR-56h Hand in an exam (FR-98, OS-21), the twin of the website's HandInSheet: opened by "Hand in now" on any exam
 * item. It counts the items with no answer yet and says what closing the app does instead (NFR-41). "Keep going" is the
 * main button and has the focus, so a slip never ends an exam. [onStay] is "Keep going", the back gesture or a tap
 * outside: back to the item, the timer still running. [onHandIn] hands in the answers given so far (SCR-57).
 */
@Composable
fun HandInSheet(state: HandInState, text: Text, onStay: () -> Unit, onHandIn: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s56h_title), onClose = onStay, actions = {
        Button(text.t(TextKeys.s56h_stay), onStay, autofocus = true)
        Button(text.t(TextKeys.s56g_handin), onHandIn, kind = ButtonKind.SECOND, icon = R.drawable.ic_check)
    }) {
        BasicText(text.handInLine(state.unanswered, state.total), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        Note(text.t(TextKeys.s56h_close))
        Instruction(R.drawable.ic_check, text.t(TextKeys.s56h_ins))
    }
}
