package ph.fslquest.app.features.onboarding

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * @param offline the guest way still works; log in says it needs internet (FR-125).
 * @param accounts false until accounts exist (S4): no Log in button is drawn (audit answer 3).
 */
data class WelcomeState(val offline: Boolean = false, val accounts: Boolean = true)

/**
 * SCR-02 Welcome (F-03, F-04; FR-01, FR-03, FR-125), the twin of the website's WelcomeScreen: "Start learning" as a
 * guest is the big button and needs no typing and no account; log in or sign up is second.
 */
@Composable
fun WelcomeScreen(state: WelcomeState, text: Text, onStart: () -> Unit, onLogin: () -> Unit) {
    AppFrame(top = {
        TopBar(text.t(TextKeys.brand), chips = if (state.offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList())
    }) {
        CardScreen(mascot = { Mascot(use = BaoUse.welcome, line = text.t(TextKeys.s02_bubble)) }) {
            Title(text.t(TextKeys.s02_title))
            BasicText(text.t(TextKeys.s02_lead), style = LocalType.current.body)
            Instruction(R.drawable.ic_play, text.t(TextKeys.s02_ins))
            ActionRow {
                Button(text.t(TextKeys.s02_guest), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play)
                if (state.accounts) Button(text.t(TextKeys.btn_login), onLogin, kind = ButtonKind.SECOND, icon = R.drawable.ic_log_in, off = state.offline)
            }
            if (state.offline) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s02_offline), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
            } else {
                InlineStatus(R.drawable.ic_smartphone, text.t(TextKeys.s02_guestnote))
            }
        }
    }
}
