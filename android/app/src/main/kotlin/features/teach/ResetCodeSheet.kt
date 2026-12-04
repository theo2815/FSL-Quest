package ph.fslquest.app.features.teach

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

/**
 * SCR-74 Reset the code: confirm (F-36; FR-74), the twin of the website's ResetCodeSheet. It says the same for every
 * class, so it has no state: the old code stops working at once, the students stay, a new code comes. "Keep this code"
 * ([onKeep], also the back gesture or a tap outside) is the main button and has the focus; the step that cannot be
 * undone is the second, warm button.
 */
@Composable
fun ResetCodeSheet(text: Text, onKeep: () -> Unit, onReset: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s74b_title), onClose = onKeep, actions = {
        Button(text.t(TextKeys.s74b_keep), onKeep, autofocus = true)
        Button(text.t(TextKeys.s74_reset), onReset, kind = ButtonKind.WARN, icon = R.drawable.ic_refresh_cw)
    }) {
        Facts(listOf(
            Fact(R.drawable.ic_lock, text.t(TextKeys.s74b_old)),
            Fact(R.drawable.ic_users, text.t(TextKeys.s74b_stay)),
            Fact(R.drawable.ic_key_round, text.t(TextKeys.s74b_new)),
        ))
        Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s74b_ins))
    }
}
