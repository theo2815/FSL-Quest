package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.Note
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

/**
 * @param card the course card's name, such as "FSL Alphabet".
 * @param items how many items: 15 to 20 (FR-128).
 * @param pass how many must pass: 80% of the items (FR-37), worked out before this screen.
 * @param guest a guest is told now that the certificate needs an account (FR-63).
 * @param accounts false until accounts exist (S4): the guest note says a pass is kept, with no Sign up button or line (audit answer 3).
 */
data class FinalQuestStartState(val header: Header, val card: TextKey, val items: Int, val pass: Int, val guest: Boolean = false, val accounts: Boolean = true)

/**
 * SCR-29 Final Quest start (F-16; FR-31, FR-36 to FR-38, FR-44, FR-63, FR-128), the twin of the website's
 * FinalQuestStartScreen: the items, the pass mark as a count ("16 of 20"), and before the quest starts that a skipped
 * camera item counts as not passed. A guest is told now that the certificate needs an account; "Start" stays the main
 * button, so a guest is never pushed to sign up ([onSignUp] opens the privacy notice, SCR-03). With no camera step
 * (FR-48) it draws no skip or tries fact.
 */
@Composable
fun FinalQuestStartScreen(state: FinalQuestStartState, text: Text, onClose: () -> Unit, onStart: () -> Unit, onSignUp: () -> Unit) {
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = { Mascot(use = BaoUse.quest_ready, line = text.t(TextKeys.s29_bubble)) }) {
            Heading(text.t(TextKeys.s29_title), Tokens.text3xl)
            InlineStatus(R.drawable.ic_trophy, text.t(TextKeys.s29_card, Slots.card to text.t(state.card)))
            Facts(
                listOfNotNull(
                    Fact(R.drawable.ic_list_checks, text.t(TextKeys.s29_items, Slots.n to state.items)),
                    Fact(R.drawable.ic_flag, text.t(TextKeys.s29_pass, Slots.n to state.pass, Slots.total to state.items)),
                    if (state.header.noCamera) null else Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s29_skip)),
                    if (state.header.noCamera) null else Fact(R.drawable.ic_refresh_cw, text.t(TextKeys.s29_tries)),
                    if (state.guest) null else Fact(R.drawable.ic_star, text.t(TextKeys.s29_retry)),
                    if (state.guest) null else Fact(R.drawable.ic_award, text.t(TextKeys.s29_cert)),
                ),
            )
            if (state.guest) {
                // With no account to sign up for, no line asks the guest to sign up (s2-19-fix, OS-4).
                Note(text.t(if (state.accounts) TextKeys.s29b_guest else TextKeys.s29b_guest_nosignup))
                Instruction(R.drawable.ic_play, text.t(if (state.accounts) TextKeys.s29b_ins else TextKeys.s26_ins))
            } else {
                Instruction(R.drawable.ic_play, text.t(TextKeys.s26_ins))
            }
            ActionRow { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }
            // Its own row, as on the website: beside Start, "Sign up with Google" broke into two lines.
            if (state.guest && state.accounts) ActionRow { Button(text.t(TextKeys.btn_signup), onSignUp, kind = ButtonKind.SECOND, icon = R.drawable.ic_log_in) }
        }
    }
}
