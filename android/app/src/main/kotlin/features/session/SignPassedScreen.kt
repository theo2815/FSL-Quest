package ph.fslquest.app.features.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.RewardBurst
import ph.fslquest.ui.StatusChip

/**
 * @param sign the sign that was asked for, and only that one (FR-41).
 * @param cameraOn the camera still runs after the pass, until Next or Skip: the "Camera on" mark shows (FR-54).
 */
data class SignPassedState(val header: Header, val count: Count, val sign: SignRef, val cameraOn: Boolean = false)

/**
 * SCR-21 Sign Check passed (F-12; FR-41, FR-52, NFR-23), the twin of the website's SignPassedScreen: words and an icon,
 * no percent; the burst plays once and is the same still picture under reduced motion. It names only the sign that was
 * asked. [onNext] is the next sign; after the last one, the lesson summary.
 */
@Composable
fun SignPassedScreen(state: SignPassedState, text: Text, onClose: () -> Unit, onNext: () -> Unit, onSkip: () -> Unit) {
    val header = state.header
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) },
            media = {
                // Where the camera view had its mark on the screen before.
                if (state.cameraOn) Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) { StatusChip(ChipStatus.CAMERA_ON, text.t(TextKeys.cam_on)) }
                RewardBurst(text.t(TextKeys.s21_word), line = text.t(TextKeys.s21_line, Slots.sign to state.sign.word))
                Mascot(use = BaoUse.check_passed, line = text.t(TextKeys.s21_bubble))
            },
        ) {
            SessionStep(header, text, onSkip) {
                Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s21_ins))
                ActionRow { Button(text.t(TextKeys.btn_next), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
            }
        }
    }
}
