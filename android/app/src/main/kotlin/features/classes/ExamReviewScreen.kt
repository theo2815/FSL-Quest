package ph.fslquest.app.features.classes

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Exit
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.R
import ph.fslquest.ui.ResultLine
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar

/**
 * @param title the exam's title as typed (FR-20).
 * @param result items right of how many, never a percent (FR-102).
 * @param opens before the close time: when the answers open ("Dec 8, 5:00 PM"), and only the result shows (FR-102).
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 * @param items after the close time: each item and its result.
 */
data class ExamReviewState(val title: String, val result: Count, val opens: String? = null, val items: List<ExamItem> = emptyList())

/**
 * SCR-58 Exam review (F-28; FR-102, FR-110), the twin of the website's ExamReviewScreen: answer by answer, only after
 * the close time; before it, the result and when the answers open. Each result is an icon and words; a missed or skipped
 * camera item can be flagged ([onFlag] with its number, SCR-60). No character. [onBack] goes to the class page.
 */
@Composable
fun ExamReviewScreen(state: ExamReviewState, text: Text, onBack: () -> Unit, onFlag: (item: Int) -> Unit) {
    val result = text.t(TextKeys.s57_res, Slots.n to state.result.n, Slots.total to state.result.total)
    AppFrame(top = { TopBar(state.title, exit = Exit(close = false, text.t(TextKeys.btn_back), onBack)) }) {
        if (state.opens != null) {
            CardScreen {
                Title(text.t(TextKeys.s58_title))
                InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s57_review, Slots.date to state.opens), tone = Tone.LOCKED, status = ExamStatus.NOT_OPEN.mark)
                ResultLine(result)
                Instruction(R.drawable.ic_timer, text.t(TextKeys.s58b_ins))
                ActionRow { Button(text.t(TextKeys.s57_back), onBack, kind = ButtonKind.SECOND, icon = R.drawable.ic_arrow_left) }
            }
        } else {
            FocusScreen {
                Title(text.t(TextKeys.s58_title))
                ResultLine(result)
                Instruction(R.drawable.ic_flag, text.t(TextKeys.s58_ins))
                // shortcut: one column at every width (the website puts two rows side by side where they fit); a
                // feature reads no width, so a grid of rows would be a new `ui` piece if the owner asks for it.
                for (item in state.items) {
                    val row = text.examRow(item)
                    ListRow(
                        row.title, status = row.mark,
                        actions = if (row.flag) listOf(text.flagAction(row) { onFlag(item.n) }) else emptyList(),
                    )
                }
            }
        }
    }
}
