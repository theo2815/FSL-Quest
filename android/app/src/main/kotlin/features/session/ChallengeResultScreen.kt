package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.RewardBurst
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.Tokens

/** FR-35: Completed at 60% of the quiz questions with every camera item passed or skipped; Mastered only when every
 *  camera item is passed; under 60%, not completed yet. Worked out before this screen, never in it. */
enum class ChallengeOutcome { MASTERED, COMPLETED, NOT_COMPLETED }

/** The camera items: passed and skipped, of all of them. */
data class CameraItems(val passed: Int, val skipped: Int, val total: Int)

/**
 * @param quiz the quiz questions answered right, of all of them.
 * @param need how many right answers complete it (60%), shown when it is not completed yet.
 * @param points the points this run added (FR-55, FR-56); null, none.
 * @param opened the name of what this run opened (FR-25), such as the Final Quest, in ready words; null, nothing.
 * @param close a close call (core's closeCall, F-059): not completed, Bao says a softer line.
 */
data class ChallengeResultState(
    val header: Header,
    val result: ChallengeOutcome,
    val quiz: Count,
    val need: Int,
    val camera: CameraItems,
    val points: Int? = null,
    val opened: String? = null,
    val close: Boolean = false,
)

/** Bao's line: "So close!" when not completed and not a close call; on a close call a softer line. A completed Challenge
 *  with no camera step names no camera item (OS-2). */
fun challengeBubble(result: ChallengeOutcome, close: Boolean, noCamera: Boolean = false): TextKey = when {
    result == ChallengeOutcome.MASTERED -> TextKeys.s28a_bubble
    result == ChallengeOutcome.COMPLETED -> if (noCamera) TextKeys.s28a_bubble else TextKeys.s28b_bubble
    close -> TextKeys.bao_s28c
    else -> TextKeys.s15a_bubble
}

/**
 * SCR-28 Challenge result (F-15; FR-25, FR-31, FR-35, FR-52, FR-55, FR-56), the twin of the website's
 * ChallengeResultScreen: Mastered, Completed or not completed yet, each said with an icon and words. Results count items
 * ("5 of 6 right"), never a percent or a sign score. Not completed yet says what completes it, never a scolding word;
 * its title says it, so no status line repeats it. With no camera step (FR-48) it draws no camera fact and no "what
 * makes it Mastered" line. [onTryAgain] starts the Challenge again; the best result stays (FR-31).
 */
@Composable
fun ChallengeResultScreen(
    state: ChallengeResultState,
    text: Text,
    onClose: () -> Unit,
    onContinue: () -> Unit,
    onTryAgain: () -> Unit,
    onMap: () -> Unit,
) {
    val done = state.result != ChallengeOutcome.NOT_COMPLETED
    val cam = state.camera
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = { Mascot(line = text.t(challengeBubble(state.result, state.close, state.header.noCamera))) }) {
            // Mastered is the bigger win (OS-27): its title is the burst with a star; Completed stays calm.
            when (state.result) {
                ChallengeOutcome.MASTERED -> {
                    RewardBurst(text.t(TextKeys.s28a_title), icon = R.drawable.ic_star, heading = true)
                    InlineStatus(R.drawable.ic_star, text.t(TextKeys.s28a_status), tone = Tone.RIGHT)
                }
                ChallengeOutcome.COMPLETED -> {
                    Heading(text.t(TextKeys.s28b_title), Tokens.text3xl)
                    InlineStatus(R.drawable.ic_circle_check, text.t(TextKeys.s28b_status), tone = Tone.RIGHT)
                }
                ChallengeOutcome.NOT_COMPLETED -> Heading(text.t(TextKeys.s28c_title), Tokens.text3xl)
            }
            Facts(
                listOfNotNull(
                    Fact(R.drawable.ic_list_checks, text.t(TextKeys.s28a_quiz, Slots.n to state.quiz.n, Slots.total to state.quiz.total)),
                    if (!done) Fact(R.drawable.ic_info, text.t(TextKeys.s28c_need, Slots.n to state.need, Slots.total to state.quiz.total))
                    else if (state.header.noCamera) null
                    else if (cam.skipped > 0) Fact(R.drawable.ic_camera, text.t(TextKeys.s28b_cam, Slots.passed to cam.passed, Slots.skipped to cam.skipped))
                    else Fact(R.drawable.ic_camera, text.t(TextKeys.s28a_cam, Slots.n to cam.passed, Slots.total to cam.total)),
                    if (state.result == ChallengeOutcome.COMPLETED && !state.header.noCamera) Fact(R.drawable.ic_star, text.t(TextKeys.s26_mastered)) else null,
                    state.points?.let { Fact(R.drawable.ic_sparkles, text.t(TextKeys.s15b_points, Slots.points to it)) },
                    state.opened?.let { Fact(R.drawable.ic_lock_open, text.t(TextKeys.s24_opened, Slots.lesson to it)) },
                ),
                big = true,
            )
            if (done) {
                Instruction(R.drawable.ic_map, text.t(TextKeys.s24_ins))
                ActionRow {
                    Button(text.t(TextKeys.btn_continue), onContinue, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right)
                    if (state.result == ChallengeOutcome.COMPLETED) Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.SECOND, icon = R.drawable.ic_refresh_cw)
                }
            } else {
                Instruction(R.drawable.ic_rotate_ccw, text.t(TextKeys.s28c_ins))
                ActionRow {
                    Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.GO, icon = R.drawable.ic_refresh_cw)
                    Button(text.t(TextKeys.s28c_map), onMap, kind = ButtonKind.SECOND, icon = R.drawable.ic_map)
                }
            }
        }
    }
}
