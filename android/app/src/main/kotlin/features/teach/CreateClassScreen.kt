package ph.fslquest.app.features.teach

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar

/** TYPE: the first look. EMPTY: "Create" was tapped with no name (NFR-33). OFFLINE: creating needs internet (FR-125). */
enum class CreateStatus { TYPE, EMPTY, OFFLINE }

/** @param name the name typed so far, kept offline. Shown to students as typed (FR-20). A sample value. */
data class CreateClassState(val status: CreateStatus, val name: String = "")

/**
 * SCR-72 Create a class (F-35; FR-70, FR-125, NFR-33), the twin of the website's CreateClassScreen: one name, then
 * "Create"; the class gets its own code. Offline the typed name stays and "Create" is off, with the reason in words.
 * [onCreate] gets the typed name.
 */
@Composable
fun CreateClassScreen(state: CreateClassState, text: Text, onBack: () -> Unit, onCreate: (name: String) -> Unit) {
    var name by remember { mutableStateOf(state.name) }
    val offline = state.status == CreateStatus.OFFLINE
    val chips = if (offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList()
    AppFrame(top = { TopBar(text.t(TextKeys.btn_create), exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) }) {
        CardScreen {
            Title(text.t(TextKeys.s72_title))
            // 60 characters, as the website; no requirement names a longest name (plan § Fields for AR-2). The name kind
            // is one line that wraps a long name and never takes a line break (AF-10).
            Field(
                text.t(TextKeys.s72_label),
                kind = FieldKind.NAME,
                value = name,
                maxLength = 60,
                hint = if (state.status == CreateStatus.TYPE) text.t(TextKeys.s72_hint) else null,
                error = if (state.status == CreateStatus.EMPTY) text.t(TextKeys.s72b_err) else null,
                left = state.status == CreateStatus.EMPTY,
                onValueChange = { name = it },
            )
            // The code line is the instruction, so one stays in view with the character hidden (NFR-23).
            if (offline) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s72c_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
                Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s72c_ins))
            } else {
                Instruction(R.drawable.ic_key_round, text.t(TextKeys.s72_code))
            }
            ActionRow { Button(text.t(TextKeys.btn_createnow), { onCreate(name) }, icon = R.drawable.ic_plus, off = offline) }
        }
    }
}
