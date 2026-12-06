package ph.fslquest.app.features.classes

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Note
import ph.fslquest.ui.R
import ph.fslquest.ui.ResultLine
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/** OPEN: Start shows (FR-93, FR-94); NOT_OPEN: it is on this phone and stays locked until its open time (FR-96);
 *  NOT_DOWNLOADED: it is not on this phone and the phone is offline (FR-96); CANCELLED by the teacher (FR-130); CLOSED:
 *  past its close time, or no attempts left (FR-93, FR-94), so the review opens (FR-102). */
enum class ExamStatus {
    OPEN, NOT_OPEN, NOT_DOWNLOADED, CANCELLED, CLOSED;

    /** Its name for the checks, as the website's: `not-open`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/**
 * @param className the class name and [title] the exam's title, as typed (FR-20).
 * @param date as it is shown, such as "Dec 8, 5:00 PM": when it closes (open), opens (not open) or closed (closed).
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 * @param minutes the time limit (FR-92); [items] how many items.
 * @param attempts used and allowed; the best counts (FR-94, FR-104).
 * @param best closed: the best attempt's items right (FR-104); null when no attempt was made.
 */
data class ExamStartState(
    val className: String,
    val title: String,
    val status: ExamStatus,
    val date: String,
    val minutes: Int,
    val items: Int,
    val attempts: Count,
    val best: Count? = null,
    val offline: Boolean = false,
)

/**
 * SCR-55 Exam start (F-28; FR-93, FR-94, FR-96, FR-99, FR-104, FR-130), the twin of the website's ExamStartScreen: the
 * title, the time limit, the attempts, the close time and, before Start, that a skipped camera item counts as not passed
 * until the teacher looks. Start only while it is open ([onStart]: the first item, the timer starts at once). No
 * character from here to the end of the timer. [onReview] opens the answers after the close time (SCR-58); [onCheck]
 * looks for an exam that is not on this phone once more.
 */
@Composable
fun ExamStartScreen(state: ExamStartState, text: Text, onBack: () -> Unit, onStart: () -> Unit, onReview: () -> Unit, onCheck: () -> Unit) {
    val date = Slots.date to state.date
    val body = LocalType.current.body
    val back = @Composable { kind: ButtonKind -> Button(text.t(TextKeys.s57_back), onBack, kind = kind, icon = R.drawable.ic_arrow_left) }
    AppFrame(top = {
        TopBar(
            state.className,
            exit = Exit(close = false, text.t(TextKeys.btn_back), onBack),
            chips = if (state.offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList(),
        )
    }) {
        CardScreen {
            Title(state.title)
            when (state.status) {
                ExamStatus.OPEN -> {
                    InlineStatus(R.drawable.ic_lock_open, text.t(TextKeys.s55_open, date), status = state.status.mark)
                    // The three facts lead, bigger (OS-18); the skip rule stands apart.
                    Facts(
                        listOf(
                            Fact(R.drawable.ic_timer, text.t(TextKeys.s55_time, Slots.n to state.minutes)),
                            Fact(R.drawable.ic_list_checks, text.t(TextKeys.s55_items, Slots.n to state.items)),
                            Fact(R.drawable.ic_refresh_cw, text.t(TextKeys.s55_att, Slots.n to state.attempts.n + 1, Slots.total to state.attempts.total)),
                        ),
                        big = true,
                    )
                    Note(text.t(TextKeys.s55_skip))
                    Facts(listOf(Fact(R.drawable.ic_smartphone, text.t(TextKeys.s55_offline))))
                    Instruction(R.drawable.ic_play, text.t(TextKeys.s55_ins))
                    ActionRow { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }
                }
                ExamStatus.NOT_OPEN -> {
                    InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s55b_when, date), tone = Tone.LOCKED, status = state.status.mark)
                    InlineStatus(R.drawable.ic_download, text.t(TextKeys.s55b_ready))
                    Instruction(R.drawable.ic_timer, text.t(TextKeys.s55b_ins))
                    ActionRow {
                        Button(text.t(TextKeys.btn_start), {}, kind = ButtonKind.GO, icon = R.drawable.ic_lock, off = true)
                        back(ButtonKind.QUIET)
                    }
                }
                ExamStatus.NOT_DOWNLOADED -> {
                    ErrorState(text.t(TextKeys.s55c_title), text.t(TextKeys.s55c_msg), icon = R.drawable.ic_wifi_off)
                    Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s55c_ins))
                    ActionRow { Button(text.t(TextKeys.s55c_check), onCheck, kind = ButtonKind.QUIET, icon = R.drawable.ic_refresh_cw) }
                }
                ExamStatus.CANCELLED -> {
                    InlineStatus(R.drawable.ic_x, text.t(TextKeys.s55d_status), status = state.status.mark)
                    BasicText(text.t(TextKeys.s55d_msg), style = body)
                    Instruction(R.drawable.ic_arrow_left, text.t(TextKeys.s55d_ins))
                    ActionRow { back(ButtonKind.SECOND) }
                }
                ExamStatus.CLOSED -> {
                    InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s55e_closed, date), tone = Tone.LOCKED, status = state.status.mark)
                    state.best?.let { ResultLine(text.t(TextKeys.s57_res, Slots.n to it.n, Slots.total to it.total), small = true) }
                    InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s55e_att, Slots.n to state.attempts.n, Slots.total to state.attempts.total))
                    Instruction(R.drawable.ic_clipboard_list, text.t(TextKeys.s55e_ins))
                    ActionRow { Button(text.t(TextKeys.s55e_see), onReview, kind = ButtonKind.GO, icon = R.drawable.ic_clipboard_list) }
                }
            }
        }
    }
}
