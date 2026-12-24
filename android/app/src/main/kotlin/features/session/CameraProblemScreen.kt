package ph.fslquest.app.features.session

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
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

enum class CameraProblem {
    /** The user or the phone said no to the camera. */
    REFUSED,

    /** No camera was found (FR-46). */
    MISSING,

    /** Another app has the camera. */
    IN_USE,

    /** Blocked for good: the fix is in the phone's settings. */
    BLOCKED,
}

data class CameraProblemState(val header: Header, val problem: CameraProblem)

/**
 * SCR-17 Camera refused or not found (F-13, F-14; FR-45, FR-46, NFR-28), the twin of the website's CameraProblemScreen:
 * four problems, each with how to fix it, "Try again" ([onTryAgain] asks for the camera again) and "Skip for now", so a
 * broken camera is never a dead end. A refused camera gets the phone's own steps (the website shows its address-bar step
 * instead). On BLOCKED, [onTryAgain] opens this app's page in the phone's settings (openAppCameraSettings; the caller wires
 * it, S3-27b) and the instruction says so; the website hides the button there: a browser cannot open its own site settings.
 * "Skip for now" is there on all four. In an exam (SCR-56d, SCR-56e) it says the timer keeps running, shows no character,
 * and makes "Skip for now" the main way on (the clock is running).
 */
@Composable
fun CameraProblemScreen(state: CameraProblemState, text: Text, onClose: () -> Unit, onTryAgain: () -> Unit, onSkip: () -> Unit) {
    val exam = state.header.run == Run.EXAM
    val timer = @Composable { if (state.header.timer != null) InlineStatus(R.drawable.ic_timer, text.t(TextKeys.s56d_timer)) }
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = if (withBao(state.header)) ({ Mascot(use = BaoUse.camera_unavailable, line = text.t(TextKeys.s17_bubble)) }) else null) {
            SessionStep(state.header, text, onSkip, main = exam) {
                when (state.problem) {
                    CameraProblem.REFUSED -> {
                        Heading(text.t(TextKeys.s17a_title), Tokens.text2xl)
                        Facts(listOf(Fact(R.drawable.ic_settings, text.t(TextKeys.s17_how1)), Fact(R.drawable.ic_camera, text.t(TextKeys.s17_how2))))
                        timer()
                        Instruction(R.drawable.ic_skip_forward, text.t(TextKeys.s17a_ins))
                    }
                    CameraProblem.MISSING -> {
                        Heading(text.t(TextKeys.s17b_title), Tokens.text2xl)
                        BasicText(text.t(TextKeys.s17b_msg_phone), style = LocalType.current.body) // never the website's webcam line
                        timer()
                        Instruction(R.drawable.ic_skip_forward, text.t(TextKeys.cam_skiponly))
                    }
                    CameraProblem.IN_USE -> {
                        Heading(text.t(TextKeys.s17c_title), Tokens.text2xl)
                        BasicText(text.t(TextKeys.s17b_msg_inuse), style = LocalType.current.body)
                        timer()
                        Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s22_ins))
                    }
                    CameraProblem.BLOCKED -> {
                        Heading(text.t(TextKeys.s17a_title), Tokens.text2xl)
                        BasicText(text.t(TextKeys.s17b_msg_blocked), style = LocalType.current.body)
                        timer()
                        Instruction(R.drawable.ic_settings, text.t(TextKeys.s17d_ins)) // the website has no such button here, so no such line
                    }
                }
                ActionRow { Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = if (exam) ButtonKind.SECOND else ButtonKind.GO, icon = R.drawable.ic_refresh_cw) }
            }
        }
    }
}
