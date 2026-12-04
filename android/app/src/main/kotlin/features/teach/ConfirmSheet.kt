package ph.fslquest.app.features.teach

import androidx.annotation.DrawableRes
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Unpublish a class lesson (SCR-79d, FR-86); Excuse or Allow a redo on a "Skipped (camera)" exam item (SCR-88e, 88f, FR-100). */
enum class ConfirmKind(val title: TextKey, val why: TextKey, val ins: TextKey, val keep: TextKey, val act: TextKey, @DrawableRes val icon: Int, val warn: Boolean) {
    UNPUBLISH(TextKeys.s79d_title, TextKeys.s79b_unpubline, TextKeys.s79d_ins, TextKeys.s79d_keep, TextKeys.s79b_unpub, R.drawable.ic_eye_off, true),
    EXCUSE(TextKeys.s88e_title, TextKeys.s88b_excuse_why, TextKeys.s88e_ins, TextKeys.s88e_keep, TextKeys.s88b_excuse, R.drawable.ic_eye_off, true),
    REDO(TextKeys.s88f_title, TextKeys.s88b_redo_why, TextKeys.s88f_ins, TextKeys.s88e_keep, TextKeys.s88b_redo, R.drawable.ic_refresh_cw, false),
}

/**
 * @param name the lesson's name, or the student's first and last name, as typed (FR-06, FR-20).
 * @param item for an exam item: the item and its sign, as shown ("Alphabet Check 1 · item 5 · Sign Check: C").
 */
data class ConfirmState(val kind: ConfirmKind, val name: String, val item: String? = null)

/**
 * The confirm a teacher's row button opens before it changes what students see or a score (OS-2), the twin of the
 * website's ConfirmSheet. One line says what the action does. The safe choice ([onKeep], also the back gesture or a tap
 * outside) is the main button and has the focus; the action ([onConfirm]) is the second button. Nothing changes until
 * the teacher taps it.
 */
@Composable
fun ConfirmSheet(state: ConfirmState, text: Text, onKeep: () -> Unit, onConfirm: () -> Unit) {
    val k = state.kind
    Sheet(open = true, title = text.t(k.title), onClose = onKeep, actions = {
        Button(text.t(k.keep), onKeep, autofocus = true)
        Button(text.t(k.act), onConfirm, kind = if (k.warn) ButtonKind.WARN else ButtonKind.SECOND, icon = k.icon)
    }) {
        BasicText(state.name, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        if (state.item != null) BasicText(state.item, style = LocalType.current.body)
        InlineStatus(R.drawable.ic_info, text.t(k.why))
        Instruction(k.icon, text.t(k.ins))
    }
}
