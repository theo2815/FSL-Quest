package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R

/**
 * @param sign the one sign asked for (FR-41).
 * @param tries which try of this sign (FR-44).
 * @param reason the checker cannot see the hands, for one of four reasons: a plain message, and no try is used (FR-51).
 * @param cameraOn false once the checker stops: the frame reads "Camera off" (FR-54).
 * @param row a Challenge item of 2 or 3 signs in a row, each with its mark (SCR-27, FR-34); [sign] is the one now.
 * @param tooDark the room is too dark to see a hand: the camera view says so until there is light (FR-51).
 */
data class SigningState(
    val header: Header,
    val count: Count,
    val sign: SignRef,
    val tries: Count,
    val reason: CannotSeeReason? = null,
    val cameraOn: Boolean = true,
    val row: List<RowSign>? = null,
    val tooDark: Boolean = false,
)

private fun cantSeeKey(reason: CannotSeeReason): TextKey = when (reason) {
    CannotSeeReason.NO_HAND -> TextKeys.s20b_alert_nohand
    CannotSeeReason.PARTLY_OUT -> TextKeys.s20b_alert_partlyout
    CannotSeeReason.TOO_DARK -> TextKeys.s20b_alert_toodark
    CannotSeeReason.TOO_FAR -> TextKeys.s20b_alert_toofar
}

/**
 * SCR-20 Signing (F-12, F-13, F-14; FR-42, FR-44, FR-50, FR-51, FR-54), the twin of the website's SigningScreen: the
 * mirror view, the camera-on mark and the words in a strip at the bottom of the camera view: no guide box and no clock
 * (owner, 2026-12-11). When the hands cannot be seen it says so plainly and no try is used. No character in or near the
 * camera view. When the window ends the app moves on by itself (no event).
 *
 * @param preview the live picture for the camera view; none in the gallery. [mirrorPreview] is false when it is a mirror already (FR-50).
 * @param sayDark TalkBack says the dark room's message when it comes; false when it was said on the screen before.
 */
@Composable
fun SigningScreen(
    state: SigningState, text: Text, onClose: () -> Unit, onSkip: () -> Unit,
    preview: (@Composable () -> Unit)? = null, mirrorPreview: Boolean = true, sayDark: Boolean = true,
) {
    val header = state.header
    val sign = Slots.sign to state.sign.word
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) },
            media = {
                val reason = state.reason
                if (!state.cameraOn) {
                    CameraFrame(CameraState.OFF, text.t(TextKeys.s16_f3), text.t(TextKeys.cam_off))
                } else { // one frame for both looks, so the live picture is not built again between them (F-472)
                    CameraFrame(
                        if (reason != null) CameraState.NO_HANDS else CameraState.SIGNING,
                        if (reason != null) text.t(cantSeeKey(reason)) else text.t(TextKeys.s20_now, sign),
                        text.t(TextKeys.cam_on), mirror = text.t(TextKeys.cam_mirror),
                        tries = if (reason != null) text.t(TextKeys.cam_notry) else text.t(TextKeys.cam_try1, Slots.n to state.tries.n, Slots.total to state.tries.total),
                        mirrorPreview = mirrorPreview, preview = preview,
                        dark = if (state.tooDark) text.t(TextKeys.cam_dark) else null, sayDark = sayDark, opensInView = true,
                    )
                }
                // The frames stay on this device (FR-42), as on SCR-18a.
                InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s18a_device))
            },
        ) {
            SessionStep(header, text, onSkip) {
                SignWord(text.t(TextKeys.s19_word, sign))
                state.row?.let { SignRow(it, text) }
                if (state.reason != null) Instruction(R.drawable.ic_eye, text.t(TextKeys.s20b_ins))
                else Instruction(R.drawable.ic_camera, text.t(TextKeys.s20_ins, sign))
            }
        }
    }
}
