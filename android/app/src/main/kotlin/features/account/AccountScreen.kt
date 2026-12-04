package ph.fslquest.app.features.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Field
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param first the name shown on certificates and class lists (FR-06); [last] the same.
 * @param offline saving the name and deleting need internet, so they are off and say so; log out still works (FR-125).
 * @param waiting results are not backed up yet (FR-126): the "Waiting for internet" chip; otherwise "Backed up".
 */
data class AccountState(val first: String, val last: String, val offline: Boolean = false, val waiting: Boolean = false)

/**
 * SCR-39 Account (F-07, F-04; FR-06, FR-09, FR-11, FR-125), the twin of the website's AccountScreen: change the name
 * shown on certificates and class lists, log out, delete the account; each step opens its confirm ([LogOutSheet],
 * [DeleteAccountSheet]). Offline, the name and delete are off and say why. [onSaveName] gets only a name with a first name.
 */
@Composable
fun AccountScreen(
    state: AccountState,
    text: Text,
    onBack: () -> Unit,
    onSaveName: (first: String, last: String) -> Unit,
    onLogOut: () -> Unit,
    onPrivacy: () -> Unit,
    onDelete: () -> Unit,
    onHome: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    // The typed name starts from the state; the screen keeps what the user types until Save hands it out.
    var first by remember { mutableStateOf(state.first) }
    var last by remember { mutableStateOf(state.last) }
    var tried by remember { mutableStateOf(false) }
    val need = if (state.offline) text.t(TextKeys.s39e_need) else null
    // One chip offline: the "Offline" label (FR-125) carries the backup state too (FR-126), not two that say nearly the same.
    val chip = when {
        state.offline -> ChipStatus.OFFLINE to text.t(if (state.waiting) TextKeys.s39e_waiting else TextKeys.s39e_saved)
        state.waiting -> ChipStatus.WAITING to text.t(TextKeys.chip_waiting)
        else -> ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup)
    }
    AppFrame(
        top = { TopBar(text.t(TextKeys.s38_account), exit = Exit(close = false, text.t(TextKeys.btn_back), onBack), chips = listOf(chip)) },
        nav = {
            NavTabs(text.t(TextKeys.nav_label), listOf(
                NavItem(text.t(TextKeys.nav_home), R.drawable.ic_house, onSelect = onHome),
                NavItem(text.t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, onSelect = onPractice),
                NavItem(text.t(TextKeys.nav_progress), R.drawable.ic_trophy, onSelect = onProgress),
                NavItem(text.t(TextKeys.nav_settings), R.drawable.ic_settings, current = true, onSelect = onSettings),
            ))
        },
    ) {
        // One column, held to a reading width on a wide screen, as Settings.
        Column(Modifier.widthIn(max = Tokens.bpTablet), Arrangement.spacedBy(Tokens.space4)) {
            if (state.offline) Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s39e_ins))
            Group(text.t(TextKeys.s39_name), R.drawable.ic_pencil, hint = text.t(TextKeys.s04_why)) {
                if (!state.offline) Instruction(R.drawable.ic_pencil, text.t(TextKeys.s39_ins))
                Field(
                    text.t(TextKeys.s04_first),
                    value = first,
                    error = if (first.isBlank()) text.t(TextKeys.s04_err) else null,
                    left = tried,
                    off = need,
                    wide = true,
                    onValueChange = { first = it },
                )
                Field(text.t(TextKeys.s04_last), value = last, off = need, wide = true, onValueChange = { last = it })
                if (!state.offline) ActionRow {
                    Button(text.t(TextKeys.s39_save), {
                        tried = true
                        savedName(first, last)?.let { (f, l) -> onSaveName(f, l) }
                    }, kind = ButtonKind.SECOND, icon = R.drawable.ic_check)
                }
            }
            Group(text.t(TextKeys.s39_signin), R.drawable.ic_user) {
                ActionRow { Button(text.t(TextKeys.s39_logout), onLogOut, kind = ButtonKind.SECOND, icon = R.drawable.ic_log_out) }
                ListRow(text.t(TextKeys.s38_privacy), icon = R.drawable.ic_shield_check, text = text.t(TextKeys.s38_privacy_text), onOpen = onPrivacy)
            }
            // Delete has its own place at the bottom, never level with Log out; the line repeats what its confirm deletes.
            Column(Modifier.padding(top = Tokens.space4), Arrangement.spacedBy(Tokens.space2)) {
                ActionRow { Button(text.t(TextKeys.s39_delete), onDelete, kind = ButtonKind.WARN, icon = R.drawable.ic_trash, off = state.offline) }
                if (need != null) InlineStatus(R.drawable.ic_wifi_off, need, tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
                BasicText(text.t(TextKeys.s39d_gone), style = LocalType.current.body)
            }
        }
    }
}
