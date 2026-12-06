package ph.fslquest.app.features.certificate

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param title the top bar's title: the Final Quest that was passed.
 * @param offline sign-up needs the internet, so its button is off until the device is online (FR-125).
 * @param accounts false until accounts exist (S4): no Sign up button or line, and "Not now" is the one main button (audit answer 3).
 */
data class CertificateNeedsAccountState(val title: TextKey, val offline: Boolean = false, val accounts: Boolean = true)

/**
 * SCR-33 Certificate needs an account (F-18; FR-07, FR-63, FR-125), the twin of the website's
 * CertificateNeedsAccountScreen: a guest who passed is told the certificate needs an account, that signing up needs no
 * redo, and that the pass is saved on this phone. Offline, the screen says sign-up needs the internet and its button is
 * off; "Not now" ([onNotNow]) always works. [onSignUp] opens the privacy notice (SCR-03).
 */
@Composable
fun CertificateNeedsAccountScreen(state: CertificateNeedsAccountState, text: Text, onClose: () -> Unit, onSignUp: () -> Unit, onNotNow: () -> Unit) {
    val saved = Fact(R.drawable.ic_smartphone, text.t(TextKeys.s33_saved))
    val noRedo = Fact(R.drawable.ic_award, text.t(TextKeys.s33_noredo))
    val chip = if (state.offline) ChipStatus.OFFLINE to text.t(TextKeys.chip_offline) else ChipStatus.ON_PHONE to text.t(TextKeys.chip_onphone)
    AppFrame(top = { TopBar(text.t(state.title), exit = Exit(close = true, text.t(TextKeys.fq_close), onClose), chips = listOf(chip)) }) {
        CardScreen(mascot = { Mascot(line = text.t(TextKeys.s33_bubble)) }) {
            BasicText(
                text.t(TextKeys.s33_title),
                Modifier.semantics { heading() },
                style = LocalType.current.display.copy(fontSize = Tokens.text3xl, lineHeight = Tokens.leadingTight.em),
            )
            if (!state.accounts) {
                // No account to sign up for: no line asks for one, online or not (s2-19-fix, OS-4).
                Facts(listOf(Fact(R.drawable.ic_user, text.t(TextKeys.s33_need)), saved))
                Instruction(R.drawable.ic_house, text.t(TextKeys.s33_ins_nosignup))
            } else if (state.offline) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s33b_offline), tone = Tone.OFFLINE)
                Facts(listOf(saved, noRedo))
                Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s33b_ins))
            } else {
                Facts(listOf(Fact(R.drawable.ic_user, text.t(TextKeys.s33_need)), noRedo, saved))
                Instruction(R.drawable.ic_log_in, text.t(TextKeys.s33_ins))
            }
            // Each button from its own words, so "Sign up with Google" stays on one line beside "Not now".
            ActionRow(fit = true) {
                if (state.accounts) {
                    Button(text.t(TextKeys.btn_signup), onSignUp, kind = ButtonKind.GO, icon = R.drawable.ic_log_in, off = state.offline)
                    Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.SECOND)
                } else {
                    Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.GO)
                }
            }
        }
    }
}
