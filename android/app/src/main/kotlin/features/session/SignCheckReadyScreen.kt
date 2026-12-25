package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.Note
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind

/**
 * @param count which sign of the Sign Check. In a redo (SCR-62), `n` is the exam item's number and no count shows.
 * @param sign the one sign asked for, by its name in the text language ("A"). Sign Check checks only this sign (FR-41).
 * @param tries which try of this sign (FR-44).
 * @param row a Challenge item of 2 or 3 signs in a row, in order (SCR-27, FR-34); [sign] is the one checked now.
 * @param handsSeen the checker sees hands now (CheckState.HANDS_SEEN), shown before a try is used (FR-51).
 * @param photoPath optional stand-in or demo photo path (F-418).
 * @param tooDark the room is too dark to see a hand: the camera view says so, and Start still works (FR-51).
 */
data class SignCheckReadyState(
    val header: Header,
    val count: Count,
    val sign: SignRef,
    val tries: Count,
    val row: List<RowSign>? = null,
    val handsSeen: Boolean = false,
    val photoPath: String? = null,
    val tooDark: Boolean = false,
)

/**
 * SCR-19 Sign Check, ready (F-12; FR-39, FR-50, FR-54), the twin of the website's SignCheckReadyScreen: the sign's name
 * and the signer's demo come first, then the mirror view with the words in the strip at the bottom of the camera view
 * (never a drawn hand, FR-21) and the camera-on mark. The character stays outside the camera view. [onStart] begins a try. Signs in a row (SCR-27)
 * name all their signs, in order, in the word line and the demo, each with its own mark. An exam item (SCR-56) says its
 * 3 tries first and shows no character (FR-101); a redo (SCR-62) is that one item only, with no count, and the new
 * result replaces the skip; if it does not pass, the better of the two results stays, and it says so before Start (FR-100).
 *
 * @param preview the live picture for the camera view; none in the gallery. [mirrorPreview] is false when it is a mirror already (FR-50).
 * @param sayDark TalkBack says the dark room's message when it comes; false when it was said on the screen before.
 */
@Composable
fun SignCheckReadyScreen(
    state: SignCheckReadyState, text: Text, onClose: () -> Unit, onStart: () -> Unit, onSkip: () -> Unit,
    preview: (@Composable () -> Unit)? = null, mirrorPreview: Boolean = true, sayDark: Boolean = true,
) {
    val header = state.header
    val row = state.row
    // Signs in a row show all their signs, in order, in the word line and the demo.
    val sign = Slots.sign to (row?.joinToString(", ") { it.sign.word } ?: state.sign.word)
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = if (header.run == Run.REDO) null else ({ ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) }),
            media = {
                SignWord(if (row != null) text.t(TextKeys.s27_word, Slots.signs to sign.second) else text.t(TextKeys.s19_word, sign))
                SignerBox(text.t(TextKeys.s19_demo, sign), kind = SignerKind.DEMO, photoPath = state.photoPath)
            },
        ) {
            SessionStep(header, text, onSkip, actions = { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }) {
                if (header.run == Run.REDO) {
                    InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s62_only, Slots.n to state.count.n))
                    InlineStatus(R.drawable.ic_timer, text.t(TextKeys.s62_notimer))
                    InlineStatus(R.drawable.ic_trophy, text.t(TextKeys.s62_better))
                }
                if (header.cameraOff) CameraFrame(CameraState.OFF, text.t(TextKeys.s16_f3), text.t(TextKeys.cam_off))
                else CameraFrame(
                    if (state.handsSeen) CameraState.HANDS_SEEN else CameraState.READY,
                    text.t(if (state.handsSeen) TextKeys.cam_handsSeen else TextKeys.cam_guide), text.t(TextKeys.cam_on),
                    mirror = text.t(TextKeys.cam_mirror), tries = text.t(TextKeys.cam_try1, Slots.n to state.tries.n, Slots.total to state.tries.total),
                    mirrorPreview = mirrorPreview, preview = preview,
                    dark = if (state.tooDark) text.t(TextKeys.cam_dark) else null, sayDark = sayDark,
                )
                if (row != null) {
                    SignRow(row, text)
                    InlineStatus(R.drawable.ic_info, text.t(TextKeys.s27_each))
                }
                if (header.run == Run.EXAM) Note(text.t(TextKeys.s56b_note))
                if (withBao(header)) Mascot(use = BaoUse.next_step, line = text.t(TextKeys.s19_bubble))
                if (row != null) Instruction(R.drawable.ic_play, text.t(TextKeys.s27_ins, Slots.n to row.size))
                else Instruction(R.drawable.ic_play, text.t(TextKeys.s19_ins))
            }
        }
    }
}
