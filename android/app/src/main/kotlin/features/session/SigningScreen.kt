package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.HoldRing
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

/** The signing window in whole seconds: what is left of it, and its length. The hold ring shows time, never a score (FR-52). */
data class Hold(val left: Int, val window: Int)

/**
 * @param sign the one sign asked for (FR-41).
 * @param tries which try of this sign (FR-44).
 * @param noHands too dark, or the hands are out of the frame: a plain message, and no try is used (FR-51).
 * @param row a Challenge item of 2 or 3 signs in a row, each with its mark (SCR-27, FR-34); [sign] is the one now.
 */
data class SigningState(
    val header: Header,
    val count: Count,
    val sign: TextKey,
    val tries: Count,
    val hold: Hold,
    val noHands: Boolean = false,
    val row: List<RowSign>? = null,
)

/**
 * SCR-20 Signing (F-12, F-13, F-14; FR-42, FR-44, FR-50, FR-51, FR-54), the twin of the website's SigningScreen: the
 * mirror view with the hand guide, the camera-on mark and the hold ring, which shows the seconds left, never a score.
 * When the hands cannot be seen it says so plainly and no try is used. No character in or near the camera view. When
 * the window ends the app moves on by itself (no event).
 */
@Composable
fun SigningScreen(state: SigningState, text: Text, onClose: () -> Unit, onSkip: () -> Unit) {
    val header = state.header
    val sign = Slots.sign to text.t(state.sign)
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) },
            media = {
                if (state.noHands) {
                    CameraFrame(CameraState.NO_HANDS, text.t(TextKeys.s20b_alert), text.t(TextKeys.cam_on), mirror = text.t(TextKeys.cam_mirror), tries = text.t(TextKeys.cam_notry))
                } else {
                    CameraFrame(
                        CameraState.SIGNING, text.t(TextKeys.s20_now, sign), text.t(TextKeys.cam_on),
                        mirror = text.t(TextKeys.cam_mirror), tries = text.t(TextKeys.cam_try1, Slots.n to state.tries.n, Slots.total to state.tries.total),
                    ) {
                        HoldRing(1f - state.hold.left.toFloat() / state.hold.window, text.t(TextKeys.s20_time, Slots.s to state.hold.left), color = Tokens.cOnPrimary)
                    }
                }
                // The frames stay on this device (FR-42), as on SCR-18a.
                InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s18a_device))
            },
        ) {
            SessionStep(header, text, onSkip) {
                SignWord(text.t(TextKeys.s19_word, sign))
                state.row?.let { SignRow(it, text) }
                if (state.noHands) Instruction(R.drawable.ic_eye, text.t(TextKeys.s20b_ins))
                else Instruction(R.drawable.ic_timer, text.t(TextKeys.s20_ins, sign))
            }
        }
    }
}
