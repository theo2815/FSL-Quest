package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Table
import ph.fslquest.ui.TableCell
import ph.fslquest.ui.TableRow
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * One student's attempts at the exam (FR-104, NFR-42, NFR-43).
 * @param name first and last name (FR-06).
 * @param attempts the attempts that count, never more than allowed (FR-94).
 * @param extra attempts that arrived beyond those allowed, from a second offline device: kept, not counted (NFR-43).
 * @param best the best counted attempt as items right; none before a first attempt (FR-104).
 * @param skipped camera items skipped in the best attempt, each "Skipped (camera)" until the teacher looks (FR-100).
 * @param late an attempt started in time but reached the server after the close time: it counts (NFR-42).
 */
data class ExamStudent(
    val name: String,
    val attempts: Int,
    val extra: Int = 0,
    val best: BestResult? = null,
    val skipped: Int = 0,
    val late: Boolean = false,
)

/**
 * @param title the exam's name, as typed (FR-20).
 * @param open false: not open yet, so no attempts.
 * @param date when it closed, or when it opens; Philippine time, as shown.
 * @param allowed attempts each student may make (FR-94).
 */
data class ExamResultsState(val title: String, val open: Boolean, val date: String, val allowed: Int, val students: List<ExamStudent>)

/**
 * SCR-88 Exam results (F-43; FR-100, FR-104, NFR-37, NFR-42, NFR-43), the twin of the website's ExamResultsScreen:
 * every student's attempts, the best one, and what to check: skipped camera items, "Received late", extra attempts.
 * "Open" ([onOpen], by the student's place) shows one attempt as a sheet. Results are items right, never a percent; a
 * note is an icon and words, never a colour alone. No character in the table.
 */
@Composable
fun ExamResultsScreen(
    state: ExamResultsState,
    text: Text,
    onBack: () -> Unit,
    onOpen: (index: Int) -> Unit,
    onEditExam: () -> Unit,
    onFlags: () -> Unit,
    onWork: () -> Unit,
    onStudents: () -> Unit,
    onClassSettings: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    AppFrame(
        top = { TopBar(state.title, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup))) },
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
            if (!state.open) {
                EmptyState(
                    text.t(TextKeys.s88d_title), R.drawable.ic_timer, text.t(TextKeys.s88d_ins),
                    mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s88d_bubble),
                ) { BasicText(text.t(TextKeys.s53_e1_meta, Slots.date to state.date), style = LocalType.current.body) }
                return@SubNav
            }
            Title(state.title)
            BasicText(text.t(TextKeys.s88_meta, Slots.date to state.date, Slots.n to state.allowed), style = LocalType.current.body)
            Instruction(R.drawable.ic_clipboard_list, text.t(TextKeys.s88_ins))
            InlineStatus(R.drawable.ic_trophy, text.t(TextKeys.s88_best))
            val open = text.t(TextKeys.s88_open)
            Table(
                text.t(TextKeys.s71_n, Slots.n to state.students.size),
                listOf(TextKeys.s87_h_student, TextKeys.s88_h_att, TextKeys.s88_h_best, TextKeys.s88_h_notes).map { text.t(it) },
                state.students.mapIndexed { i, s ->
                    TableRow(s.name, listOf(
                        TableCell(
                            if (s.extra > 0) text.t(TextKeys.tr_a3got, Slots.n to s.attempts + s.extra, Slots.count to s.attempts)
                            else text.t(TextKeys.tr_a1of2, Slots.n to s.attempts, Slots.total to state.allowed),
                        ),
                        TableCell(marks = s.best?.let { text.resultMarks(it) } ?: listOf(Mark(R.drawable.ic_circle, text.t(TextKeys.s88_none), status = LessonResult.NOT_STARTED.mark))),
                        // Every row's "Open" has the same words, so TalkBack also hears the student's name.
                        TableCell(
                            marks = text.examNotes(s.skipped, s.late, s.extra),
                            actions = if (s.attempts > 0) listOf(RowAction(open, R.drawable.ic_eye, name = "$open, ${s.name}") { onOpen(i) }) else emptyList(),
                        ),
                    ))
                },
            )
            ActionRow {
                Button(text.t(TextKeys.s83c_title), onEditExam, kind = ButtonKind.SECOND, icon = R.drawable.ic_pencil)
                Button(text.t(TextKeys.s87_flags), onFlags, kind = ButtonKind.SECOND, icon = R.drawable.ic_flag)
            }
        }
    }
}
