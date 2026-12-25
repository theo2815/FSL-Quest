package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckerFailure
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
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** @param failure LOAD (not ready in 10 seconds), TOO_OLD (this phone cannot run the checker, so only Skip works) or
 *  STOPPED (the checker stopped); null while it loads. In every case the camera is off and "Skip for now" is the main
 *  button (FR-45). */
data class CheckerLoadingState(val header: Header, val failure: CheckerFailure? = null)

private fun failedKey(failure: CheckerFailure): TextKey = when (failure) {
    CheckerFailure.LOAD -> TextKeys.s18b_failed_load
    CheckerFailure.TOO_OLD -> TextKeys.s18b_failed_tooold_phone // never the website's browser line
    CheckerFailure.STOPPED -> TextKeys.s18b_failed_stopped
    else -> TextKeys.s18b_failed_load // the other four are camera problems, drawn by CameraProblemScreen
}

/**
 * SCR-18 Getting the sign check ready (F-12, F-13; FR-42, FR-45, FR-54, NFR-05, NFR-33), the twin of the website's
 * CheckerLoadingScreen: the camera mark says on from the moment the camera may open, as the top bar does; a line under
 * the frame says the frames stay on this device; and
 * "Skip for now" works while it loads. Ready, the app moves on by itself (no event). If it is not ready in 10 seconds,
 * or stops, it says so in plain words with no error code, and skipping becomes the main way on ([onTryAgain] loads it
 * again; a phone too old for the checker gets no "Try again", which could not work). In an exam (SCR-56f) it says the teacher can allow a redo (FR-100), and shows no character.
 */
@Composable
fun CheckerLoadingScreen(state: CheckerLoadingState, text: Text, onClose: () -> Unit, onTryAgain: () -> Unit, onSkip: () -> Unit) {
    val header = state.header
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        val failure = state.failure
        if (failure != null) {
            CardScreen(mascot = if (withBao(header)) ({ Mascot(use = BaoUse.camera_unavailable, line = text.t(TextKeys.s18b_bubble)) }) else null) {
                SessionStep(header, text, onSkip, main = true) {
                    ErrorState(text.t(TextKeys.s18b_title), text.t(failedKey(failure)))
                    BasicText(text.t(if (header.run == Run.EXAM) TextKeys.s56f_msg else TextKeys.s18b_msg), style = LocalType.current.body)
                    Instruction(R.drawable.ic_skip_forward, text.t(if (failure == CheckerFailure.TOO_OLD) TextKeys.cam_skiponly else TextKeys.s18b_ins))
                    if (failure != CheckerFailure.TOO_OLD) {
                        ActionRow { Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.SECOND, icon = R.drawable.ic_refresh_cw) }
                    }
                }
            }
        } else {
            FocusScreen(media = {
                CameraFrame(CameraState.GETTING_READY, text.t(TextKeys.s18a_title), text.t(if (header.cameraOff) TextKeys.cam_off else TextKeys.cam_on), cameraOff = header.cameraOff)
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
