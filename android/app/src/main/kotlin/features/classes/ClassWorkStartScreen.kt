package ph.fslquest.app.features.classes

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar

/**
 * A class lesson ([title], [note] and [signs]: the teacher's note first, then the usual lesson from the picked signs,
 * FR-84, FR-88), or an assigned public lesson ([lesson]: it opens even when locked on the student's own map, and counts
 * for both, FR-90).
 * @param className the class name as typed (FR-20); [title] and [note] as the teacher typed them too.
 * @param due a date as it is shown, such as "Dec 5" (FR-85, FR-89).
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 * @param signs how many signs the teacher picked (FR-82).
 */
data class ClassWorkStartState(
    val className: String,
    val due: String,
    val title: String = "",
    val note: String? = null,
    val signs: Int = 0,
    val lesson: PublicLesson? = null,
)

/**
 * SCR-54 Class work start (F-27; FR-84, FR-85, FR-88, FR-90), the twin of the website's ClassWorkStartScreen: a class
 * lesson shows the teacher's note first, as typed; an assigned public lesson says it opens even though it is locked on
 * the student's own map. [onClose] goes back to the class page; [onStart] opens the lesson's first sign card (SCR-12).
 */
@Composable
fun ClassWorkStartScreen(state: ClassWorkStartState, text: Text, onClose: () -> Unit, onStart: () -> Unit) {
    val lesson = state.lesson
    AppFrame(top = { TopBar(state.className, exit = Exit(true, text.t(TextKeys.lesson_close), onClose)) }) {
        CardScreen(mascot = { Mascot(pose = BaoPose.look, line = text.t(if (lesson == null) TextKeys.s54_bubble else TextKeys.s54b_bubble)) }) {
            if (lesson == null) {
                Title(state.title)
                InlineStatus(R.drawable.ic_book_open, text.workLine(WorkKind.LESSON, WorkStatus.NOT_STARTED, state.due))
                state.note?.let { Note(it, kind = NoteKind.TEACHER, head = text.t(TextKeys.s54_note_h)) }
                Facts(listOf(
                    Fact(R.drawable.ic_list_checks, text.t(TextKeys.s54_signs, Slots.n to state.signs)),
                    Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s54_skip)),
                ))
            } else {
                Title(text.publicLesson(lesson.course, lesson.n))
                InlineStatus(R.drawable.ic_lock_open, text.t(TextKeys.s54b_open))
                Facts(listOf(
                    Fact(R.drawable.ic_map, text.t(TextKeys.s54b_msg)),
                    Fact(R.drawable.ic_star, text.t(TextKeys.s54b_counts)),
                    Fact(R.drawable.ic_timer, text.t(TextKeys.s54b_due, Slots.date to state.due)),
                ))
            }
            Instruction(R.drawable.ic_play, text.t(TextKeys.s54_ins))
            ActionRow { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }
        }
    }
}
