package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

data class CameraPermissionState(val header: Header)

/**
 * SCR-16 Camera permission (F-13, F-14; FR-42, FR-46, FR-54), the twin of the website's CameraPermissionScreen: the first
 * camera step only. It says in plain words that the video stays on the device and is never saved or sent, then the user
 * asks for the camera. No camera is called here: [onTurnOn] only reports the event. The app's rememberCameraPermissionRequester
 * then asks the phone (the caller wires it, S3-27b), and [CameraRun.allow] is for a yes only. "Skip for now" is always there (FR-45).
 */
@Composable
fun CameraPermissionScreen(state: CameraPermissionState, text: Text, onClose: () -> Unit, onTurnOn: () -> Unit, onSkip: () -> Unit) {
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen {
            SessionStep(state.header, text, onSkip) {
                Heading(text.t(TextKeys.s16_title), Tokens.text2xl)
                Facts(
                    listOf(
                        Fact(R.drawable.ic_shield_check, text.t(TextKeys.s16_f1)),
                        Fact(R.drawable.ic_camera, text.t(TextKeys.s16_f2)),
                        Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s16_f3)),
                    ),
                )
                Instruction(R.drawable.ic_camera, text.t(TextKeys.s16_ins))
                ActionRow { Button(text.t(TextKeys.s16_on), onTurnOn, kind = ButtonKind.GO, icon = R.drawable.ic_camera) }
            }
        }
    }
}
