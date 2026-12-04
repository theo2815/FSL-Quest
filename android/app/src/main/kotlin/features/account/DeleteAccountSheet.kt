package ph.fslquest.app.features.account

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
 * SCR-39 Delete account (F-07; FR-11, NFR-16, NFR-17; RA 10173), the twin of the website's DeleteAccountSheet: what is
 * deleted, that classes are left and taught classes close, when the server erases it, and that this phone becomes a new
 * guest. It has no state. "Keep my account" ([onKeep], also the back gesture or a tap outside) is the main button and
 * has the focus; deleting is the warm button.
 */
@Composable
fun DeleteAccountSheet(text: Text, onKeep: () -> Unit, onDelete: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s39d_title), onClose = onKeep, actions = {
        Button(text.t(TextKeys.s39d_keep), onKeep, autofocus = true)
        Button(text.t(TextKeys.s39_delete), onDelete, kind = ButtonKind.WARN, icon = R.drawable.ic_trash)
    }) {
        Facts(listOf(
            Fact(R.drawable.ic_trash, text.t(TextKeys.s39d_gone)),
            Fact(R.drawable.ic_users, text.t(TextKeys.s39d_class)),
            Fact(R.drawable.ic_shield_check, text.t(TextKeys.s39d_server)),
            Fact(R.drawable.ic_smartphone, text.t(TextKeys.s39d_phone)),
        ))
        Instruction(R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.s39d_ins))
    }
}
