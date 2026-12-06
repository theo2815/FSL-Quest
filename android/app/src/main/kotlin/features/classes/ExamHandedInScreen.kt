package ph.fslquest.app.features.classes

import androidx.compose.foundation.layout.Column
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
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.R
import ph.fslquest.ui.ResultLine
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * @param title the exam's title as typed (FR-20).
 * @param result items right of how many, never a percent (FR-102).
 * @param skipped how many camera items are "Skipped (camera)" (FR-99).
 * @param attempt this attempt of how many; the best counts (FR-94, FR-104). Null: not shown.
 * @param reviewOpens when the answers open, as it is shown ("Dec 8, 5:00 PM"; FR-102).
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 * @param timeUp time ran out, so the answers so far were handed in by themselves, and the item on screen counts as not
 *   answered (FR-98).
 * @param sent sent to the teacher, or saved and waiting for the internet (FR-97, FR-122).
 * @param flag the missed or skipped camera items, each named with its own "Report a camera miss" (FR-110). The review
 *   list stays locked until the close time (FR-102).
 */
data class ExamHandedInState(
    val title: String,
    val result: Count,
    val skipped: Int,
    val reviewOpens: String,
    val sent: Boolean,
    val attempt: Count? = null,
    val timeUp: Boolean = false,
    val offline: Boolean = false,
    val flag: List<ExamItem> = emptyList(),
)

/**
 * SCR-57 Exam handed in (F-28; FR-97, FR-98, FR-99, FR-102, FR-104, FR-110), the twin of the website's
 * ExamHandedInScreen: the result at once, as items right, never a percent; how many camera items were skipped; when the
 * answers open. Each missed or skipped camera item is named with its own flag ([onFlag] with its number, SCR-60), while
 * the review stays locked. Offline it is saved and sent later. No character. [onBack] is "Back to class".
 */
@Composable
fun ExamHandedInScreen(state: ExamHandedInState, text: Text, onBack: () -> Unit, onFlag: (item: Int) -> Unit) {
    val body = LocalType.current.body
    val review = Fact(R.drawable.ic_lock, text.t(TextKeys.s57_review, Slots.date to state.reviewOpens))
    AppFrame(top = {
        TopBar(
            state.title,
            chips = listOfNotNull(
                if (state.offline) ChipStatus.OFFLINE to text.t(TextKeys.chip_offline) else null,
                if (state.sent) null else ChipStatus.WAITING to text.t(TextKeys.chip_waiting),
            ),
        )
    }) {
        CardScreen {
            if (state.timeUp) {
                Title(text.t(TextKeys.s57b_title))
                BasicText(text.t(TextKeys.s57b_msg), style = body)
                BasicText(text.t(TextKeys.s57b_item), style = body)
            } else {
                Title(text.t(TextKeys.s57_title))
                BasicText(text.t(TextKeys.s57_kind), style = body)
            }
            ResultLine(text.t(TextKeys.s57_res, Slots.n to state.result.n, Slots.total to state.result.total))
            if (state.sent) {
                Facts(listOfNotNull(
                    if (state.skipped > 0) Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s57_skipped, Slots.n to state.skipped)) else null,
                    state.attempt?.let { Fact(R.drawable.ic_refresh_cw, text.t(TextKeys.s55_att, Slots.n to it.n, Slots.total to it.total)) },
                    review,
                ))
                InlineStatus(R.drawable.ic_cloud_check, text.t(TextKeys.s57_sent))
            } else {
                InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s57b_wait), status = ChipStatus.WAITING.mark)
                Facts(listOf(review))
            }
            if (state.flag.isNotEmpty()) Column {
                for (item in state.flag) {
                    val row = text.examRow(item)
                    ListRow(
                        row.title, status = row.mark, flat = true,
                        actions = listOf(text.flagAction(row) { onFlag(item.n) }),
                    )
                }
            }
            Instruction(
                R.drawable.ic_arrow_left,
                text.t(if (!state.sent) TextKeys.s57b_ins else if (state.flag.isNotEmpty()) TextKeys.s57_ins else TextKeys.s55d_ins),
            )
            ActionRow { Button(text.t(TextKeys.s57_back), onBack, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_left) }
        }
    }
}
