package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.app.LocalNumbers
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.MissHint
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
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
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A miss, with the camera still on, unless it was lost or a skip is being saved (the header's cameraOff).
 * @param tries the try that comes next (FR-44).
 * @param hint the one camera hint of three (FR-52).
 * @param tip the FSL reviewer's tip for the sign; null until the reviewer has written it, and then no tip row shows.
 * @param onlySkip no try is left: only "Skip for now" is drawn, no "Try again" and no tries count (FR-44).
 */
data class Miss(val tries: Count, val hint: MissHint, val tip: String? = null, val onlySkip: Boolean = false)

/**
 * @param sign the sign that was asked for, and only that one (FR-41).
 * @param miss null after 3 misses: the demo plays again with the camera off, then 3 more tries (FR-44).
 * @param photoPath optional stand-in or demo photo path (F-418).
 * @param tooDark the room is too dark to see a hand: the camera view says so, and Try again still works (FR-51).
 */
data class SignMissedState(val header: Header, val count: Count, val sign: SignRef, val miss: Miss?, val photoPath: String? = null, val tooDark: Boolean = false)

private fun hintKey(hint: MissHint): TextKey = when (hint) {
    MissHint.MORE_LIGHT -> TextKeys.s22_hint_light
    MissHint.MOVE_CLOSER_OR_FARTHER -> TextKeys.s22_hint_distance
    MissHint.SIGN_SLOWER -> TextKeys.s22_hint_slower
    MissHint.MAKE_THE_MOVE -> TextKeys.s22_hint_move
}

/**
 * SCR-22 Sign Check missed (F-12, F-13, F-14; FR-41, FR-44, FR-52), the twin of the website's SignMissedScreen: the miss
 * is about the sign, never the user, in the warm miss colour with an icon and words, and no percent. It gives the
 * sign's tip and one camera hint, and names only the sign that was asked. After 3 misses the demo plays again with the
 * camera off. [onTryAgain] is the next try; after the replay, Sign Check ready again.
 *
 * @param sayDark TalkBack says the dark room's message when it comes; false when it was said on the screen before.
 */
@Composable
fun SignMissedScreen(state: SignMissedState, text: Text, onClose: () -> Unit, onTryAgain: () -> Unit, onSkip: () -> Unit, sayDark: Boolean = true) {
    val header = state.header
    val sign = Slots.sign to state.sign.word
    val miss = state.miss
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = { ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s12a_count, state.count)) },
            media = {
                if (miss == null) {
                    SignWord(text.t(TextKeys.s19_word, sign))
                    SignerBox(text.t(TextKeys.s19_demo, sign), kind = SignerKind.DEMO, photoPath = state.photoPath)
                } else if (header.cameraOff) {
                    CameraFrame(CameraState.OFF, text.t(TextKeys.s16_f3), text.t(TextKeys.cam_off))
                } else {
                    CameraFrame(
                        CameraState.READY, text.t(TextKeys.cam_guide), text.t(TextKeys.cam_on),
                        mirror = text.t(TextKeys.cam_mirror),
                        tries = if (miss.onlySkip) null else text.t(TextKeys.cam_try1, Slots.n to miss.tries.n, Slots.total to miss.tries.total),
                        dark = if (state.tooDark) text.t(TextKeys.cam_dark) else null, sayDark = sayDark,
                    )
                }
            },
        ) {
            SessionStep(
                header, text, onSkip,
                actions = if (miss?.onlySkip == true) null else ({ Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.GO, icon = R.drawable.ic_refresh_cw) }),
            ) {
                if (miss == null) {
                    Heading(text.t(TextKeys.s22b_title), Tokens.text2xl)
                    BasicText(text.t(TextKeys.s22b_msg, Slots.n to LocalNumbers.current.tries.more), style = LocalType.current.body)
                    Mascot(pose = BaoPose.look, line = text.t(TextKeys.bao_lesson_retry))
                    Instruction(R.drawable.ic_play, text.t(TextKeys.s22b_ins))
                } else {
                    InlineStatus(R.drawable.ic_x, text.t(TextKeys.s22_miss, sign), tone = Tone.MISS)
                    if (miss.tip != null) Note(miss.tip, kind = NoteKind.MISTAKE, head = text.t(TextKeys.s22_tip))
                    Note(text.t(hintKey(miss.hint)), head = text.t(TextKeys.s22_hint_label))
                    Mascot(use = BaoUse.check_retry, line = text.t(TextKeys.bao_s22a))
                    if (miss.onlySkip) Instruction(R.drawable.ic_skip_forward, text.t(TextKeys.cam_skiponly))
                    else Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s22_ins))
                }
            }
        }
    }
}
