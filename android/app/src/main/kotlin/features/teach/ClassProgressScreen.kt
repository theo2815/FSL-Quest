package ph.fslquest.app.features.teach

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.TextKeys
import ph.fslquest.data.Text
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Disclosure
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Loading
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Table
import ph.fslquest.ui.TableCell
import ph.fslquest.ui.TableRow
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar

/** The results; none yet; getting the latest; or offline, the last copy saved on this device (FR-125). */
enum class ProgressStatus { READY, NONE, LOADING, OFFLINE }

/** A student's first and last name (FR-06) and one result per piece of work, in the order of the work (FR-108). */
data class ProgressStudent(val name: String, val results: List<WorkResult>)

/**
 * @param className as typed (FR-20).
 * @param saved offline: when the copy shown was saved, as shown.
 * @param work the class work, one column each: class lessons, assigned lessons, exams. Class work only, never a
 * student's other lessons (NFR-15).
 */
data class ClassProgressState(
    val className: String,
    val status: ProgressStatus,
    val work: List<WorkName>,
    val students: List<ProgressStudent>,
    val saved: String = "",
)

/**
 * SCR-87 Class progress (F-44; FR-108, FR-111, FR-125, NFR-15, NFR-26, NFR-37), the twin of the website's
 * ClassProgressScreen: each student's state or best result for every piece of class work, skipped camera items marked;
 * class work only, and the page says so. A table from 600 dp of its own width, one card per student under it. No
 * character in the table. The ways on and a count come before the table; the students to follow up come first and the
 * others fold away (AF-43). Online, "1 Skipped (camera)" is a quiet button to that item's flag ([onSkipped], by the
 * student's place and the work's place); offline it stays a mark, as the flags need the internet.
 */
@Composable
fun ClassProgressScreen(
    state: ClassProgressState,
    text: Text,
    onBack: () -> Unit,
    onExamResults: () -> Unit,
    onFlags: () -> Unit,
    onSkipped: (student: Int, work: Int) -> Unit,
    onExport: () -> Unit,
    onWork: () -> Unit,
    onStudents: () -> Unit,
    onClassSettings: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    val chips = when (state.status) {
        ProgressStatus.LOADING -> emptyList()
        ProgressStatus.OFFLINE -> listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline))
        else -> listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup))
    }
    AppFrame(
        top = { TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        val links = text.sections(Section.RESULTS) {
            when (it) {
                Section.WORK -> onWork()
                Section.STUDENTS -> onStudents()
                else -> onClassSettings()
            }
        }
        SubNav(text.t(TextKeys.s53_sections), links) {
            if (state.status == ProgressStatus.NONE) {
                EmptyState(
                    text.t(TextKeys.s87b_title), R.drawable.ic_book_open, text.t(TextKeys.s87b_ins),
                    mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s87b_bubble),
                ) {
                    // The "Work" section link has the same words, so TalkBack also hears the class's name.
                    val work = text.t(TextKeys.s73_work)
                    Button(work, onWork, kind = ButtonKind.SECOND, icon = R.drawable.ic_book_open, name = "$work, ${state.className}")
                }
                return@SubNav
            }
            Title(text.t(TextKeys.s87_title))
            if (state.status == ProgressStatus.LOADING) {
                Loading(text.t(TextKeys.s87c_load))
                Instruction(R.drawable.ic_circle_dashed, text.t(TextKeys.s87c_ins))
                return@SubNav
            }
            if (state.status == ProgressStatus.OFFLINE) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s87d_saved, Slots.date to state.saved), tone = Tone.OFFLINE, status = ChipStatus.OFFLINE.mark)
                Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s87d_ins))
            } else {
                Instruction(R.drawable.ic_clipboard_list, text.t(TextKeys.s87_ins))
            }
            InlineStatus(R.drawable.ic_eye_off, text.t(TextKeys.s87_only))
            if (state.status == ProgressStatus.READY) {
                ActionRow {
                    Button(text.t(TextKeys.s87_examres), onExamResults, kind = ButtonKind.SECOND, icon = R.drawable.ic_list_checks)
                    Button(text.t(TextKeys.s87_flags), onFlags, kind = ButtonKind.SECOND, icon = R.drawable.ic_flag)
                    Button(text.t(TextKeys.s73_export), onExport, kind = ButtonKind.SECOND, icon = R.drawable.ic_download)
                }
            }
            val notStarted = state.students.count { s -> LessonResult.NOT_STARTED in s.results }
            if (notStarted > 0) InlineStatus(R.drawable.ic_circle, text.t(TextKeys.s87_count, Slots.n to notStarted, Slots.total to state.students.size))
            val rows = state.students.mapIndexed { i, s -> needsLook(s.results) to TableRow(s.name, s.results.mapIndexed { w, r -> text.cell(state, s.name, r) { onSkipped(i, w) } }) }
            // If nobody needs a look, every student shows and nothing folds.
            val shown = if (rows.any { it.first }) rows.filter { it.first }.map { it.second } else rows.map { it.second }
            val folded = rows.map { it.second } - shown.toSet()
            val columns = listOf(text.t(TextKeys.s87_h_student)) + state.work.map { text.workTitle(it.title, it.lesson) }
            Table(text.t(TextKeys.s87_cap, Slots.n to shown.size), columns, shown)
            if (folded.isNotEmpty()) {
                Disclosure(text.t(TextKeys.s87_more, Slots.n to folded.size), icon = R.drawable.ic_users) {
                    Table(text.t(TextKeys.s87_cap, Slots.n to folded.size), columns, folded)
                }
            }
        }
    }
}

/** A result cell; online, the skipped camera items are a quiet button under the result, which names its student for TalkBack. */
private fun Text.cell(state: ClassProgressState, student: String, r: WorkResult, onSkipped: () -> Unit): TableCell {
    if (r !is BestResult || r.skipped == 0 || state.status != ProgressStatus.READY) return TableCell(marks = resultMarks(r))
    val label = t(TextKeys.s87_skip1, Slots.n to r.skipped)
    return TableCell(marks = resultMarks(r.copy(skipped = 0)), actions = listOf(RowAction(label, R.drawable.ic_camera_off, name = "$label, $student", onClick = onSkipped)))
}
