package ph.fslquest.app.features.account

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.theme.LocalType

/** The 3 moments a guest sees it, each once (FR-10): the first mastered lesson, a finished topic, before a Final Quest. */
enum class ReminderMoment { LESSON, TOPIC, FINAL }

data class SignUpReminderState(val moment: ReminderMoment)

/**
 * SCR-07 Sign-up reminder (F-06; FR-10, FR-63), the twin of the website's SignUpReminderSheet: shown to a guest at 3
 * moments, each once, and closed with one tap ("Not now", the back gesture or a tap outside: [onNotNow]). Its host
 * screen opens it; "Not now" is the safe choice and has the focus.
 */
@Composable
fun SignUpReminderSheet(state: SignUpReminderState, text: Text, onSignUp: () -> Unit, onNotNow: () -> Unit) {
    // Each moment has its own title and Bao line, so the third reminder does not read as the first again (AF-25).
    val (title, bubble) = when (state.moment) {
        ReminderMoment.LESSON -> TextKeys.s07_a_title to TextKeys.s07_bubble
        ReminderMoment.TOPIC -> TextKeys.s07_b_title to TextKeys.s07_b_bubble
        ReminderMoment.FINAL -> TextKeys.s07_c_title to TextKeys.s07_c_bubble
    }
    Sheet(open = true, title = text.t(title), onClose = onNotNow, actions = {
        Button(text.t(TextKeys.btn_signup), onSignUp, icon = R.drawable.ic_log_in)
        Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.SECOND, autofocus = true)
    }) {
        Mascot(line = text.t(bubble))
        Instruction(R.drawable.ic_cloud_check, text.t(TextKeys.s07_ins))
        // Before a Final Quest the reason is the certificate, which needs an account (FR-63).
        BasicText(text.t(if (state.moment == ReminderMoment.FINAL) TextKeys.s07_c_why else TextKeys.s07_why), style = LocalType.current.body)
    }
}
