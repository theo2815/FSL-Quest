package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.app.LocalNumbers
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.OptionState
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.QuizOption
import ph.fslquest.ui.R
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.Tone

/** After the answer an option may carry its mark: the pick that was right, the pick that was not, and the right answer (FR-29). */
enum class PickMark(val state: OptionState, val words: TextKey) {
    RIGHT(OptionState.RIGHT, TextKeys.mark_right), MISS(OptionState.MISS, TextKeys.mark_notthis), ANSWER(OptionState.ANSWER, TextKeys.mark_answer),
}

data class PickOption(val label: String, val mark: PickMark? = null)

/** Set once answered: right or wrong, with the right answer, shows at once (FR-29). */
data class PickResult(val right: Boolean, val answer: String)

/**
 * @param count which question of the quiz's 5 (FR-128).
 * @param resumed an exam reopened after the app closed: the timer kept running, and it goes on at [count], the next
 *   unanswered item (NFR-41).
 * @param chosen an exam item's answer, once tapped: the option's index. It shows as chosen, with no right or wrong, and
 *   is saved as given (NFR-41).
 * @param box the signer box's words, such as a stand-in's "Stand-in: letter A"; null keeps "Signer photo for question n".
 * @param photo the sign is a photo; false, a video (FR-27). @param photoPath the photo's asset.
 */
data class WatchPickState(
    val header: Header,
    val count: Count,
    val options: List<PickOption>,
    val result: PickResult? = null,
    val resumed: Boolean = false,
    val chosen: Int? = null,
    val box: String? = null,
    val photo: Boolean = true,
    val photoPath: String? = null,
)

/**
 * SCR-13 Quick Quiz: Watch & Pick (F-11; FR-28, FR-29, FR-52, FR-128), the twin of the website's WatchPickScreen: one
 * tap answers; right or wrong and the right answer show at once, each with an icon and words; a miss is about the sign,
 * in a warm colour, never a scolding. The options are one column on a phone, 2 x 2 when there is room. In a practice
 * set (SCR-37) it says practice never lowers the stars (FR-69). In an exam (SCR-56) it says each answer is saved
 * (NFR-41) and that no internet changes nothing (NFR-42); reopened, it says the timer kept running. One such line at
 * most, and none in the last minute, so the question comes first (audit L901).
 */
@Composable
fun WatchPickScreen(state: WatchPickState, text: Text, onClose: () -> Unit, onPick: (index: Int) -> Unit, onNext: () -> Unit) {
    val header = state.header
    val practice = header.run == Run.PRACTICE
    val exam = header.run == Run.EXAM
    val answered = state.result != null || state.chosen != null
    AppFrame(top = { SessionTop(header, text, onClose) }) {
        FocusScreen(
            head = {
                ProgressBar(state.count.n, state.count.total, text.count(header, TextKeys.s13_count, state.count))
                when {
                    // Nothing before the question in the last minute: the top bar says offline.
                    header.timer != null && lastMinute(header.timer.left, LocalNumbers.current) -> Unit
                    state.resumed -> InlineStatus(R.drawable.ic_rotate_ccw, text.t(TextKeys.s56g_back, Slots.n to state.count.n))
                    exam && header.offline -> InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s56g_off), tone = Tone.OFFLINE)
                }
            },
            media = {
                SignerBox(
                    state.box ?: text.t(if (practice) TextKeys.s37_media else TextKeys.s13_media, Slots.n to state.count.n),
                    kind = if (state.photo) SignerKind.PHOTO else SignerKind.VIDEO,
                    photoPath = state.photoPath,
                )
                // No character while the exam's timer runs.
                if (withBao(header)) when (state.result?.right) {
                    true -> Mascot(use = BaoUse.lesson_correct, small = true, line = text.t(TextKeys.bao_lesson_correct))
                    false -> Mascot(use = BaoUse.lesson_retry, line = text.t(TextKeys.bao_lesson_retry))
                    null -> Unit
                }
            },
        ) {
            val result = state.result
            when {
                result?.right == true -> Note(text.t(TextKeys.s13_right, Slots.answer to result.answer), kind = NoteKind.RIGHT)
                result != null -> Note(text.t(TextKeys.s13_miss, Slots.answer to result.answer), kind = NoteKind.MISTAKE)
                !answered -> Instruction(R.drawable.ic_circle_question_mark, text.t(TextKeys.s13_ins))
            }
            OptionGrid(
                state.options.mapIndexed { i, option ->
                    {
                        val chosen = state.chosen == i
                        QuizOption(
                            onPick = { if (!answered) onPick(i) },
                            label = option.label,
                            state = option.mark?.state ?: if (answered && !chosen) OptionState.OFF else OptionState.REST,
                            mark = option.mark?.let { text.t(it.words) } ?: if (chosen) text.t(TextKeys.mark_chosen) else null,
                            chosen = chosen,
                        )
                    }
                },
            )
            if (practice) InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s36_safe))
            if (exam && !header.offline) InlineStatus(R.drawable.ic_cloud_check, text.t(TextKeys.s56_saved))
            if (answered) {
                Instruction(R.drawable.ic_arrow_right, text.t(if (exam) TextKeys.s30b_ins else TextKeys.s13_ins_next))
                ActionRow { Button(text.t(TextKeys.btn_next), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
            }
        }
    }
}
