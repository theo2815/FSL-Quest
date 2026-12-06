package ph.fslquest.app.features.teach

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BigCode
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Table
import ph.fslquest.ui.TableCell
import ph.fslquest.ui.TableRow
import ph.fslquest.ui.TopBar

/**
 * A student of the class: first and last name (FR-06), the date they joined, as shown, and how many pieces of class
 * work they have done. Only class work, never their other progress (NFR-15).
 * Sample values until S5: the class and teach state holders fill them.
 */
data class Student(val name: String, val joined: String, val done: Int)

/**
 * @param className as typed (FR-20).
 * @param code the join code, shown with "Copy code" while nobody has joined.
 * @param work how many pieces of class work the class has.
 */
data class StudentsState(val className: String, val code: String, val work: Int, val students: List<Student>)

/**
 * SCR-75 Students list (F-37; FR-06, FR-76, NFR-15, NFR-37), the twin of the website's StudentsScreen: each student's
 * name, joined date and class work done, and a warm "Remove" that only opens its confirm (SCR-76, OS-2). A table from
 * 600 dp of its own width, one card per student under it, never a sideways scroll. Empty: share the code. [onRemove]
 * gets the student's place in the list.
 */
@Composable
fun StudentsScreen(
    state: StudentsState,
    text: Text,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onRemove: (index: Int) -> Unit,
    onWork: () -> Unit,
    onResults: () -> Unit,
    onClassSettings: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    AppFrame(
        top = {
            TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup)))
        },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        val links = text.sections(Section.STUDENTS) {
            when (it) {
                Section.WORK -> onWork()
                Section.RESULTS -> onResults()
                else -> onClassSettings()
            }
        }
        SubNav(text.t(TextKeys.s53_sections), links) {
            if (state.students.isNotEmpty()) {
                Instruction(R.drawable.ic_users, text.t(TextKeys.s75_ins))
                val remove = text.t(TextKeys.btn_remove)
                Table(
                    text.t(TextKeys.s71_n, Slots.n to state.students.size),
                    listOf(TextKeys.s75_h_name, TextKeys.s75_h_joined, TextKeys.s75_h_done, TextKeys.s75_h_act).map { text.t(it) },
                    state.students.mapIndexed { i, s ->
                        TableRow(s.name, listOf(
                            TableCell(s.joined),
                            TableCell(text.t(TextKeys.s75_done, Slots.n to s.done, Slots.total to state.work)),
                            // Every row's "Remove" has the same words, so TalkBack also hears the student's name.
                            TableCell(
                                actions = listOf(RowAction(remove, R.drawable.ic_user_minus, warn = true, note = text.t(TextKeys.s75_remove_why), name = "$remove, ${s.name}") { onRemove(i) }),
                                beside = true,
                            ),
                        ))
                    },
                )
            } else {
                EmptyState(
                    text.t(TextKeys.s75b_title), R.drawable.ic_share_2, text.t(TextKeys.s75b_ins),
                    mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s75b_bubble),
                ) { BigCode(state.code, copy = text.t(TextKeys.btn_copy), onCopy = onCopy) }
            }
        }
    }
}
