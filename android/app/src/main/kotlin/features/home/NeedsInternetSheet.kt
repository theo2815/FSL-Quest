package ph.fslquest.app.features.home

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet

/**
 * SCR-40 Needs internet (F-22; FR-120, FR-125), the twin of the website's NeedsInternetSheet: an action that needs
 * internet, tried offline, says so instead of failing, in two lines: what needs internet (the title) and that the
 * lessons still work. It has no state. Its host screen opens it; "OK, got it" (also the back gesture or a tap outside,
 * [onOk]) is the safe choice and has the focus.
 */
@Composable
fun NeedsInternetSheet(text: Text, onOk: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s40_title), onClose = onOk, actions = {
        Button(text.t(TextKeys.btn_ok), onOk, kind = ButtonKind.SECOND, autofocus = true)
    }) {
        Mascot(use = BaoUse.offline, line = text.t(TextKeys.s40_bubble))
        Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s40_more))
    }
}
