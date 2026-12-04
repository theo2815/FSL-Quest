package ph.fslquest.app.features.classes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.ResultLine
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param className as typed (FR-20).
 * @param leaderboard the teacher left the leaderboard on (FR-107): its link shows.
 * @param results the student's class work, the same as the teacher sees of this student (FR-113). Empty: nothing done yet.
 */
data class MyResultsState(val className: String, val results: List<WorkResult>, val leaderboard: Boolean = true)

/**
 * SCR-61 My class results (F-31; FR-100, FR-110, FR-111, FR-113), the twin of the website's MyResultsScreen: each piece
 * of class work with its result as a count of items, never a percent, and each noted item with the teacher's decision
 * in words and an icon. What the student can do now comes first, under "Needs you"; then one card per piece of work, its
 * items as flat rows. The character rests only when empty. [onRedo] gets the work's place in the list and the item's
 * number (SCR-62, FR-100).
 */
@Composable
fun MyResultsScreen(
    state: MyResultsState,
    text: Text,
    onBack: () -> Unit,
    onWork: () -> Unit,
    onLeaderboard: () -> Unit,
    onRedo: (work: Int, item: Int) -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    AppFrame(
        top = { TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        val links = text.sections(Section.RESULTS, state.leaderboard) { if (it == Section.WORK) onWork() else onLeaderboard() }
        SubNav(text.t(TextKeys.s53_sections), links) {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space4)) {
                if (state.results.isEmpty()) {
                    EmptyState(
                        text.t(TextKeys.s61b_title), R.drawable.ic_book_open, text.t(TextKeys.s61b_ins),
                        mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s61b_bubble),
                    ) {
                        // The section link above has the same words, so TalkBack also hears where this one leads.
                        val label = text.t(TextKeys.s53_work)
                        Button(label, onWork, icon = R.drawable.ic_book_open, name = "${label}: ${text.t(TextKeys.s61b_ins)}")
                    }
                } else {
                    Results(state.results, text, onRedo)
                }
            }
        }
    }
}

@Composable
private fun Results(results: List<WorkResult>, text: Text, onRedo: (Int, Int) -> Unit) {
    val needs = needsYou(results)
    // The redo line only while a redo is allowed (AF-39).
    if (needs.isEmpty()) {
        Instruction(R.drawable.ic_book_open, text.t(TextKeys.s61_ins0))
    } else {
        Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s61_ins))
        Group(text.t(TextKeys.s61_needs), R.drawable.ic_refresh_cw) {
            for ((w, work, item) in needs) {
                val row = text.notedRow(item)
                val label = text.t(TextKeys.s61_redobtn)
                ListRow(row.title, flat = true, status = row.mark, notes = listOf(work), buttons = {
                    // Every redo button has the same words, so TalkBack also hears the item after them.
                    Button(label, { onRedo(w, item.n!!) }, icon = R.drawable.ic_refresh_cw, name = "${label}: ${row.title}")
                })
            }
        }
    }
    for (work in results) {
        val lines = text.resultLines(work)
        Group(work.title, if (work is ExamResult) WorkKind.EXAM.icon else WorkKind.LESSON.icon) {
            BasicText(lines.meta, style = LocalType.current.body.copy(color = Tokens.cText2))
            lines.count?.let { ResultLine(it, small = true) }
            lines.mark?.let { InlineStatus(it) }
            for (item in work.items.filterNot { it.redoable }) {
                val row = text.notedRow(item)
                ListRow(row.title, flat = true, status = row.mark, notes = listOfNotNull(row.why))
            }
        }
    }
}
