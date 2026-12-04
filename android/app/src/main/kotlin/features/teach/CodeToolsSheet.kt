package ph.fslquest.app.features.teach

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.BigCode
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Switch
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.Tokens

/**
 * @param code the 6-character join code (FR-72, FR-73).
 * @param codeOn whether new students can join with it (FR-75). Off: struck through and said in words.
 * @param offline the switch and "Reset code" change the server, so they are off and say why (FR-125).
 */
data class CodeToolsState(val code: String, val codeOn: Boolean = true, val offline: Boolean = false)

/**
 * SCR-74 Join code tools (F-36; FR-73 to FR-75, FR-125), the twin of the website's CodeToolsSheet: the code large,
 * "Copy code", the switch that lets new students join, and "Reset code". The switch says its state in words (NFR-26) and
 * acts at once: it can be turned back on, and the students already in the class stay. "Done" ([onDone], also the back
 * gesture or a tap outside) is the safe choice, set apart from Reset (AF-41). [onReset] opens its confirm (FR-74).
 */
@Composable
fun CodeToolsSheet(state: CodeToolsState, text: Text, onCopy: () -> Unit, onSwitch: (on: Boolean) -> Unit, onReset: () -> Unit, onDone: () -> Unit) {
    val (icon, ins) = when {
        state.offline -> R.drawable.ic_wifi_off to TextKeys.s74d_ins
        state.codeOn -> R.drawable.ic_key_round to TextKeys.s74_ins
        else -> R.drawable.ic_lock_open to TextKeys.s74c_ins
    }
    Sheet(open = true, title = text.t(TextKeys.s73_tools), onClose = onDone, actions = {
        if (state.codeOn) {
            Button(text.t(TextKeys.btn_copy), onCopy, icon = R.drawable.ic_copy)
            Button(text.t(TextKeys.s74_reset), onReset, kind = ButtonKind.SECOND, icon = R.drawable.ic_refresh_cw, off = state.offline)
        }
        // More room above "Done" than between Copy and Reset, so a tap meant for Done never lands on Reset.
        Button(text.t(TextKeys.btn_done), onDone, Modifier.padding(top = Tokens.space3), kind = ButtonKind.QUIET, autofocus = true)
    }) {
        BigCode(state.code, off = !state.codeOn, state = if (state.codeOn) null else text.t(TextKeys.s74c_off))
        if (state.offline) InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s74d_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
        Switch(
            text.t(TextKeys.s74_join),
            on = state.codeOn,
            onChange = onSwitch,
            onWord = text.t(TextKeys.mark_on),
            offWord = text.t(TextKeys.mark_off),
            text = if (state.codeOn && !state.offline) text.t(TextKeys.s74b_stay) else null,
            off = if (state.offline) text.t(TextKeys.s39e_need) else null,
        )
        Instruction(icon, text.t(ins))
    }
}
