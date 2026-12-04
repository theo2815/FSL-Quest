package ph.fslquest.app.features.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Field
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * @param first the name from Google, to confirm or change (FR-06); [last] the same.
 * @param backedUp the guest progress is now in the account (FR-07, FR-126): the "Backed up" chip and its line.
 * @param left the user has already left the first-name field, so an empty name shows its error at once.
 */
data class CheckNameState(val first: String, val last: String, val backedUp: Boolean = false, val left: Boolean = false)

/** The name Save hands out: trimmed, or null while the first name is empty. The last name may stay empty. */
internal fun savedName(first: String, last: String): Pair<String, String>? =
    if (first.isBlank()) null else first.trim() to last.trim()

/**
 * SCR-04 Check your name (F-04, F-07; FR-06), the twin of the website's CheckNameScreen: the name from Google, confirmed
 * before the first certificate or class join. An empty first name shows its error after the user leaves the field, or
 * taps Save (the Field rule). [onSave] gets the first and the last name.
 */
@Composable
fun CheckNameScreen(state: CheckNameState, text: Text, onSave: (first: String, last: String) -> Unit) {
    // The typed name starts from the state; the screen keeps what the user types until Save hands it out.
    var first by remember { mutableStateOf(state.first) }
    var last by remember { mutableStateOf(state.last) }
    var tried by remember { mutableStateOf(false) }
    AppFrame(top = {
        TopBar(text.t(TextKeys.s04_title), chips = if (state.backedUp) listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup)) else emptyList())
    }) {
        CardScreen {
            Instruction(R.drawable.ic_pencil, text.t(TextKeys.s04_ins))
            BasicText(text.t(TextKeys.s04_why), style = LocalType.current.body)
            Field(
                text.t(TextKeys.s04_first),
                value = first,
                error = if (first.isBlank()) text.t(TextKeys.s04_err) else null,
                left = state.left || tried,
                wide = true,
                onValueChange = { first = it },
            )
            Field(text.t(TextKeys.s04_last), value = last, wide = true, onValueChange = { last = it })
            if (state.backedUp) InlineStatus(R.drawable.ic_cloud_check, text.t(TextKeys.s04_moved))
            // The fields and the button fill the narrow card, as the website's (AF-25).
            Button(text.t(TextKeys.s04_save), {
                tried = true
                savedName(first, last)?.let { (f, l) -> onSave(f, l) }
            }, Modifier.fillMaxWidth(), kind = ButtonKind.GO, icon = R.drawable.ic_check)
        }
    }
}
