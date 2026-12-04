package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind

/**
 * @param count which sign of the Sign Check.
 * @param sign the one sign asked for, by its name in the text language ("A"). Sign Check checks only this sign (FR-41).
 * @param tries which try of this sign (FR-44).
 */
data class SignCheckReadyState(val header: Header, val count: Count, val sign: TextKey, val tries: Count)

/**
 * SCR-19 Sign Check, ready (F-12; FR-39, FR-50, FR-54), the twin of the website's SignCheckReadyScreen: the sign's name
 * and the signer's demo come first, then the mirror view with a plain box as the hand guide (never a drawn hand, FR-21)
 * and the camera-on mark. The character stays outside the camera view. [onStart] begins a try.
 */
@Composable
fun SignCheckReadyScreen(state: SignCheckReadyState, text: Text, onClose: () -> Unit, onStart: () -> Unit, onSkip: () -> Unit) {
    val header = state.header
    val sign = Slots.sign to text.t(state.sign)
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) },
            media = {
                SignWord(text.t(TextKeys.s19_word, sign))
                SignerBox(text.t(TextKeys.s19_demo, sign), kind = SignerKind.DEMO)
            },
        ) {
            SessionStep(header, text, onSkip, actions = { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }) {
                CameraFrame(
                    CameraState.READY, text.t(TextKeys.cam_guide), text.t(TextKeys.cam_on),
                    mirror = text.t(TextKeys.cam_mirror), tries = text.t(TextKeys.cam_try1, Slots.n to state.tries.n, Slots.total to state.tries.total),
                )
                if (withBao(header)) Mascot(use = BaoUse.next_step, line = text.t(TextKeys.s19_bubble))
                Instruction(R.drawable.ic_play, text.t(TextKeys.s19_ins))
            }
        }
    }
}
