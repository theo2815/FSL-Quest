package ph.fslquest.app.features.classes

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * TYPE: the field. WRONG: a wrong code and a code that is off get the same message (FR-75). WAIT: 10 wrong codes in an
 * hour, the field is gone for 1 hour (NFR-21). GUEST: sign up first, progress kept (FR-78). OFFLINE: joining needs
 * internet (FR-125).
 */
enum class JoinStatus { TYPE, WRONG, WAIT, GUEST, OFFLINE }

/** @param code the code typed so far: 6 letters and numbers, none of 0, O, 1, I or L (FR-72). A sample value. */
data class JoinClassState(val status: JoinStatus, val code: String = "")

/**
 * SCR-50 Join a class (F-24; FR-72, FR-75, FR-78, FR-125, NFR-21), the twin of the website's JoinClassScreen: one code
 * field, not six boxes, so pasting and the keyboard's autofill work. A guest is asked to sign up first. Offline and after
 * 10 wrong codes the field is gone and the card says why once (AF-34). [onNext] gets the typed code, to check with the
 * server; [onSignUp] goes to sign-up (SCR-03) and back here; [onHome] leaves after too many wrong codes.
 */
@Composable
fun JoinClassScreen(
    state: JoinClassState,
    text: Text,
    onBack: () -> Unit,
    onNext: (code: String) -> Unit,
    onSignUp: () -> Unit,
    onNotNow: () -> Unit,
    onHome: () -> Unit,
) {
    var code by remember { mutableStateOf(state.code) }
    val chips = when (state.status) {
        JoinStatus.GUEST -> listOf(ChipStatus.ON_PHONE to text.t(TextKeys.chip_onphone))
        JoinStatus.OFFLINE -> listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline))
        else -> emptyList()
    }
    AppFrame(top = { TopBar(text.t(TextKeys.btn_join), exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) }) {
        CardScreen {
            if (state.status == JoinStatus.GUEST) {
                Title(text.t(TextKeys.s50d_title))
                Facts(listOf(Fact(R.drawable.ic_users, text.t(TextKeys.s50d_why)), Fact(R.drawable.ic_star, text.t(TextKeys.s50d_keep))))
                Instruction(R.drawable.ic_log_in, text.t(TextKeys.s50d_ins))
                // "Sign up with Google" keeps one line beside "Not now" when there is room (AF-47).
                ActionRow(fit = true) {
                    Button(text.t(TextKeys.btn_signup), onSignUp, kind = ButtonKind.GO, icon = R.drawable.ic_log_in)
                    Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.QUIET)
                }
            } else {
                Join(state.status, code, text, { code = it }, onNext, onHome)
            }
        }
    }
}

/** The card's code part: the field, or why it is gone. */
@Composable
private fun Join(status: JoinStatus, code: String, text: Text, onCode: (String) -> Unit, onNext: (String) -> Unit, onHome: () -> Unit) {
    val typing = status == JoinStatus.TYPE || status == JoinStatus.WRONG
    Title(text.t(TextKeys.s50_title))
    if (status == JoinStatus.TYPE) BasicText(text.t(TextKeys.s50_from), style = LocalType.current.body)
    if (status == JoinStatus.WAIT) ErrorState(text.t(TextKeys.s50c_title), text.t(TextKeys.s50c_msg), icon = R.drawable.ic_timer)
    if (typing) {
        // The hint stays in the wrong state, and counts the characters as they are typed (AF-34).
        Field(
            text.t(TextKeys.s50_label),
            kind = FieldKind.CODE,
            value = code,
            hint = text.t(TextKeys.s50_hint_n, Slots.n to code.length),
            error = if (status == JoinStatus.WRONG) text.t(TextKeys.s50b_err) else null,
            left = status == JoinStatus.WRONG,
            onValueChange = onCode,
        )
    }
    when (status) {
        JoinStatus.WRONG -> Instruction(R.drawable.ic_pencil, text.t(TextKeys.s50b_ins))
        JoinStatus.WAIT -> Instruction(R.drawable.ic_graduation_cap, text.t(TextKeys.s50c_ins))
        JoinStatus.OFFLINE -> Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s50e_ins))
        else -> Instruction(R.drawable.ic_key_round, text.t(TextKeys.s50_ins))
    }
    if (typing) ActionRow { Button(text.t(TextKeys.btn_next), { onNext(code) }, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
    if (status == JoinStatus.WAIT) ActionRow { Button(text.t(TextKeys.btn_tohome), onHome, kind = ButtonKind.SECOND, icon = R.drawable.ic_house) }
}
