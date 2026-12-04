package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

/** @param failed the sign check did not get ready in 10 seconds, or stopped: the third camera failure (FR-45). Then the
 *  camera is off, and "Skip for now" is the main button. */
data class CheckerLoadingState(val header: Header, val failed: Boolean = false)

/**
 * SCR-18 Getting the sign check ready (F-12, F-13; FR-42, FR-45, FR-54, NFR-05, NFR-33), the twin of the website's
 * CheckerLoadingScreen: the camera is on, so its mark shows, a line under it says the frames stay on this device, and
 * "Skip for now" works while it loads. Ready, the app moves on by itself (no event). If it is not ready in 10 seconds,
 * or stops, it says so in plain words with no error code, and skipping becomes the main way on ([onTryAgain] loads it
 * again). In an exam (SCR-56f) it says the teacher can allow a redo (FR-100), and shows no character.
 */
@Composable
fun CheckerLoadingScreen(state: CheckerLoadingState, text: Text, onClose: () -> Unit, onTryAgain: () -> Unit, onSkip: () -> Unit) {
    val header = state.header
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        if (state.failed) {
            CardScreen(mascot = if (withBao(header)) ({ Mascot(use = BaoUse.camera_unavailable, line = text.t(TextKeys.s18b_bubble)) }) else null) {
                SessionStep(header, text, onSkip, main = true) {
                    ErrorState(text.t(TextKeys.s18b_title), text.t(if (header.run == Run.EXAM) TextKeys.s56f_msg else TextKeys.s18b_msg))
                    Instruction(R.drawable.ic_skip_forward, text.t(TextKeys.s18b_ins))
                    ActionRow { Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.SECOND, icon = R.drawable.ic_refresh_cw) }
                }
            }
        } else {
            FocusScreen(media = {
                CameraFrame(CameraState.GETTING_READY, text.t(TextKeys.s18a_title), text.t(TextKeys.cam_on))
                InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s18a_device))
            }) {
                SessionStep(header, text, onSkip) {
                    Heading(text.t(TextKeys.s18a_title), Tokens.text2xl)
                    if (withBao(header)) Mascot(use = BaoUse.checker_loading, line = text.t(TextKeys.s18a_bubble))
                    Instruction(R.drawable.ic_timer, text.t(TextKeys.s18a_ins))
                }
            }
        }
    }
}
