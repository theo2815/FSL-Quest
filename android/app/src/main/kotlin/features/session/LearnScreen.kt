package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.HeadLine
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.OtherMeaning
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.SignCard
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.SignerState

/**
 * A sign's card, its words ready to show (the website's LearnState.sign).
 * @param word the meaning in the text language, and [others] in the other two (FR-19).
 * @param box what the signer box stands for ("Signer video: Thank you").
 * @param photo a letter shown as a photo: no half speed (FR-53). @param photoPath the photo's asset.
 * @param also "Also signed as", only where the FSL reviewer recorded a variant.
 * @param howTo hand shape, where, movement (FR-27). @param mistake the common mistake.
 */
data class LearnSign(
    val id: SignId,
    val word: String,
    val others: Pair<String, String>,
    val box: String,
    val photo: Boolean = false,
    val also: String? = null,
    val howTo: Triple<String, String, String>,
    val mistake: String,
    val photoPath: String? = null,
)

/** The video is loading, or is not on this device and the device is offline (FR-125). */
enum class LearnMedia { LOADING, MISSING }

/**
 * @param count which card of the lesson's 3 to 5 (FR-27). The first card has no Back.
 * @param half half speed is on (FR-132).
 * @param open the meaning in the other two languages is open.
 * @param resumed back in a lesson left part-way: Bao welcomes the learner back (CH-11F).
 */
data class LearnState(
    val header: Header,
    val count: Count,
    val sign: LearnSign,
    val media: LearnMedia? = null,
    val half: Boolean = false,
    val open: Boolean = false,
    val resumed: Boolean = false,
)

/**
 * SCR-12 Learn (F-10; FR-19, FR-27, FR-53, FR-125, FR-132), the twin of the website's LearnScreen: one sign card. The
 * video sits above the words on a phone and beside them on a laptop; the character is beside the card, never on the
 * video. The words show at once while the video loads, and a video missing offline says what to do while the lesson
 * goes on. [onNext] on the last card opens the quiz; [onTryAgain] loads the missing video again.
 */
@Composable
fun LearnScreen(
    state: LearnState,
    text: Text,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onHalf: () -> Unit,
    onPause: () -> Unit,
    onTryAgain: () -> Unit,
) {
    val sign = state.sign
    // No video tools for a photo, nor while there is no video to play.
    val tools = !sign.photo && state.media == null
    AppFrame(
        top = { SessionTop(state.header, text, onClose) },
        bar = {
            ActionRow(sticky = true) {
                Button(text.t(TextKeys.btn_next), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right)
                if (state.count.n > 1) Button(text.t(TextKeys.btn_back), onBack, kind = ButtonKind.SECOND, icon = R.drawable.ic_arrow_left)
            }
        },
    ) {
        FocusScreen(wide = true, head = {
            ProgressBar(state.count.n, state.count.total, text.t(TextKeys.s12a_count, Slots.n to state.count.n, Slots.total to state.count.total))
        }) {
            SignCard(
                signer = {
                    when (state.media) {
                        LearnMedia.LOADING -> SignerBox(text.t(TextKeys.signer_loading), state = SignerState.LOADING)
                        LearnMedia.MISSING -> SignerBox(
                            text.t(TextKeys.signer_missing), state = SignerState.MISSING,
                            retryLabel = text.t(TextKeys.btn_tryagain), onRetry = onTryAgain,
                        )
                        null -> SignerBox(
                            sign.box,
                            kind = if (sign.photo) SignerKind.PHOTO else SignerKind.VIDEO,
                            state = if (state.half) SignerState.HALF else SignerState.REST,
                            photoPath = sign.photoPath,
                        )
                    }
                },
                meaning = sign.word,
                moreLabel = text.t(TextKeys.meaning_more),
                others = listOf(
                    OtherMeaning(text.t(TextKeys.meaning_other1), sign.others.first),
                    OtherMeaning(text.t(TextKeys.meaning_other2), sign.others.second),
                ),
                howto = listOf(
                    HeadLine(text.t(TextKeys.howto_shape), sign.howTo.first),
                    HeadLine(text.t(TextKeys.howto_where), sign.howTo.second),
                    HeadLine(text.t(TextKeys.howto_move), sign.howTo.third),
                ),
                halfLabel = if (tools) text.t(TextKeys.btn_half) else null,
                half = state.half,
                onHalf = onHalf,
                pauseLabel = if (tools) text.t(TextKeys.btn_pause) else null,
                onPause = onPause,
                open = state.open,
                mistake = HeadLine(text.t(TextKeys.note_mistake), sign.mistake),
                also = sign.also?.let { HeadLine(text.t(TextKeys.note_also), it) },
            )
            // Bao adds a feeling; the instruction line under it says what to do (audit L555).
            if (state.resumed) Mascot(use = BaoUse.lesson_resume, line = text.t(TextKeys.bao_lesson_resume))
            else if (state.count.n == 1) Mascot(pose = BaoPose.look, line = text.t(TextKeys.bao_lesson_learn))
            if (state.media == LearnMedia.MISSING) Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s12d_ins))
            else Instruction(R.drawable.ic_eye, text.t(TextKeys.s12_ins))
        }
    }
}
