package ph.fslquest.app.features.teach

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.data.dateWords
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mark
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar

/**
 * PICK: the first look. ASSIGNED: a lesson of this course is already given to the class, so it is off and says so.
 * OFFLINE: assigning needs internet (FR-125).
 */
enum class AssignStatus { PICK, ASSIGNED, OFFLINE }

/** A course's lesson by number; [assigned] is the due date of one already given to this class, as shown. */
data class AssignItem(val n: Int, val assigned: String? = null)

/**
 * @param course the course whose lessons are listed (FR-89).
 * @param lesson the lesson picked so far, by number.
 * @param due the due date as the date field holds it (YYYY-MM-DD), or "" for none (FR-89).
 */
data class AssignLessonState(
    val status: AssignStatus,
    val course: CourseId,
    val lessons: List<AssignItem>,
    val lesson: Int? = null,
    val due: String = "",
)

/**
 * SCR-81 Assign a public lesson (F-41; FR-89, FR-90, FR-125), the twin of the website's AssignLessonScreen: a course, a
 * lesson of it and an optional due date. It opens for students even if locked on their map, and counts for the class and
 * for them. A lesson already given to the class is off and says so; offline "Assign" is off, with the reason in words.
 * [onCourse] lists another course's lessons; [onAssign] gets the lesson and the due date. No character in a builder.
 */
@Composable
fun AssignLessonScreen(
    state: AssignLessonState,
    text: Text,
    onBack: () -> Unit,
    onCourse: (CourseId) -> Unit,
    onAssign: (lesson: Int?, due: String) -> Unit,
) {
    var lesson by remember { mutableStateOf(state.lesson) }
    var due by remember { mutableStateOf(state.due) }
    val offline = state.status == AssignStatus.OFFLINE
    val chips = if (offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList()
    AppFrame(top = { TopBar(text.t(TextKeys.s73_assign), exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) }) {
        FocusScreen(wide = true) {
            if (offline) InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s81c_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
            Instruction(
                if (offline) R.drawable.ic_wifi_off else R.drawable.ic_tree_palm,
                text.t(when (state.status) { AssignStatus.PICK -> TextKeys.s81_ins; AssignStatus.ASSIGNED -> TextKeys.s81b_ins; AssignStatus.OFFLINE -> TextKeys.s81c_ins }),
            )
            // The course beside its lessons from 600 dp, one under the other on a phone, as the website.
            OptionGrid(listOf(
                {
                    Group(text.t(TextKeys.s81_course), R.drawable.ic_tree_palm) {
                        for (course in CourseId.entries) ChoiceRow(text.t(course.title), course == state.course, { onCourse(course) })
                    }
                },
                {
                    Group(text.t(TextKeys.s81_lesson), R.drawable.ic_book_open) {
                        for (item in state.lessons) ChoiceRow(
                            text.t(TextKeys.s81_l, Slots.n to item.n),
                            item.n == lesson,
                            { lesson = item.n },
                            off = item.assigned != null,
                            sub = item.assigned?.let { Mark(R.drawable.ic_circle_check, text.t(TextKeys.s81b_already_d, Slots.date to it), status = TeachStatus.ASSIGNED.mark) },
                        )
                    }
                },
            ))
            Field(
                text.t(TextKeys.s79_due), kind = FieldKind.DATE, value = due, hint = text.t(TextKeys.s79_duehint), words = text.dateWords(due),
                done = text.t(TextKeys.btn_done), cancel = text.t(TextKeys.btn_cancel), onValueChange = { due = it },
            )
            Facts(listOf(Fact(R.drawable.ic_lock_open, text.t(TextKeys.s81_opens)), Fact(R.drawable.ic_star, text.t(TextKeys.s81_counts))))
            ActionRow { Button(text.t(TextKeys.s81_btn), { onAssign(lesson, due) }, icon = R.drawable.ic_check, off = offline) }
        }
    }
}
