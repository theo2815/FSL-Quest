package ph.fslquest.app.features.teach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ph.fslquest.app.LocalNumbers
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.data.dateWords
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * NEW: before it is published. PUBLISHED: students see it (FR-86). OFFLINE: publishing and saving need internet, and
 * what the teacher picked stays on the screen (FR-125).
 */
enum class LessonStatus { NEW, PUBLISHED, OFFLINE }

/**
 * @param name the lesson's name, as typed (FR-20). No requirement names this field (plan § Fields for AR-2).
 * @param signs the picked signs in the order students learn them (FR-83).
 * @param results how many students have a result. Above 0 the signs are locked; the note and the due date can still
 *   change (FR-86, Q-14).
 * @param note the note to students, as typed, up to the note limit of numbers.json (FR-84, FR-20).
 * @param due the due date as the date field holds it (YYYY-MM-DD), or "" for none (FR-85).
 */
data class LessonDetailsState(
    val status: LessonStatus,
    val name: String = "",
    val signs: List<SignRef> = emptyList(),
    val results: Int = 0,
    val note: String = "",
    val due: String = "",
)

/** What the teacher typed, handed over with Publish, Save as draft and Save changes. */
data class LessonDetails(val name: String, val note: String, val due: String)

/**
 * SCR-79 Lesson builder, order, note and due date (F-39; FR-83 to FR-86, FR-88), the twin of the website's
 * LessonDetailsScreen: "Move up" and "Move down" set the order with no dragging ([onMove] gets the sign's index and -1
 * or 1); a note of up to 500 characters and an optional due date; "Publish" or "Save as draft". Once a student has a
 * result the signs are locked, with the reason. Once published, "Save changes" ([onSave]) and the quiet "Unpublish",
 * which only opens its confirm (SCR-79d, OS-2). Offline what was typed stays and publishing is off, with the reason in
 * words (FR-125). No character in a builder.
 */
@Composable
fun LessonDetailsScreen(
    state: LessonDetailsState,
    text: Text,
    onBack: () -> Unit,
    onMove: (index: Int, by: Int) -> Unit,
    onPublish: (LessonDetails) -> Unit,
    onSaveDraft: (LessonDetails) -> Unit,
    onSave: (LessonDetails) -> Unit,
    onUnpublish: () -> Unit,
) {
    var name by remember { mutableStateOf(state.name) }
    var note by remember { mutableStateOf(state.note) }
    var due by remember { mutableStateOf(state.due) }
    val published = state.status == LessonStatus.PUBLISHED
    val offline = state.status == LessonStatus.OFFLINE
    val locked = state.results > 0
    val typed = { LessonDetails(name, note, due) }
    val chips = when {
        published -> listOf(ChipStatus.PUBLISHED to text.t(TextKeys.s79b_pub))
        offline -> listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline))
        else -> emptyList()
    }
    AppFrame(top = { TopBar(if (published) state.name else text.t(TextKeys.s73_newlesson), exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) }) {
        FocusScreen(head = if (published) null else {
            { BasicText(text.t(TextKeys.s79_step), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2)) }
        }) {
            if (offline) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s79c_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
                BasicText(text.t(TextKeys.s79c_kept), style = LocalType.current.body)
            }
            Instruction(
                when { published -> R.drawable.ic_pencil; offline -> R.drawable.ic_wifi_off; else -> R.drawable.ic_list_checks },
                text.t(when { published -> TextKeys.s79b_ins; offline -> TextKeys.s79c_ins; else -> TextKeys.s79_ins }),
            )
            if (!published) Field(text.t(TextKeys.s79_name), kind = FieldKind.NAME, value = name, maxLength = LocalNumbers.current.limits.nameChars, onValueChange = { name = it })
            Group(text.t(TextKeys.s79_order), R.drawable.ic_list_checks, hint = if (published) null else text.t(TextKeys.s79_orderhint)) {
                if (locked) InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s79b_locked, Slots.n to state.results), tone = Tone.LOCKED)
                val up = text.t(TextKeys.s79_up)
                val down = text.t(TextKeys.s79_down)
                state.signs.forEachIndexed { i, sign ->
                    val word = sign.word
                    // The name, then the two square buttons on its line, as the website; a long name wraps beside them.
                    Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(word, Modifier.weight(1f), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
                        if (!locked) {
                            // Every row's buttons have the same words, so TalkBack also hears the sign after them.
                            Button(up, { onMove(i, -1) }, kind = ButtonKind.SECOND, icon = R.drawable.ic_arrow_up, iconOnly = true, off = i == 0, name = "$up, $word")
                            Button(down, { onMove(i, 1) }, kind = ButtonKind.SECOND, icon = R.drawable.ic_arrow_down, iconOnly = true, off = i == state.signs.lastIndex, name = "$down, $word")
                        }
                    }
                }
            }
            Field(text.t(TextKeys.s79_note), kind = FieldKind.LONG, value = note, maxLength = LocalNumbers.current.limits.noteChars, hint = text.t(TextKeys.s79_count_n, Slots.n to note.length), onValueChange = { note = it })
            Field(
                text.t(TextKeys.s79_due), kind = FieldKind.DATE, value = due, hint = text.t(TextKeys.s79_duehint), words = text.dateWords(due),
                done = text.t(TextKeys.btn_done), cancel = text.t(TextKeys.btn_cancel), onValueChange = { due = it },
            )
            if (published) {
                // The note comes before Unpublish, which is quiet and only opens its confirm (OS-2, SCR-79d).
                InlineStatus(R.drawable.ic_info, text.t(TextKeys.s79b_unpubline))
                ActionRow {
                    Button(text.t(TextKeys.s79b_save), { onSave(typed()) }, icon = R.drawable.ic_check)
                    Button(text.t(TextKeys.s79b_unpub), onUnpublish, kind = ButtonKind.QUIET, icon = R.drawable.ic_eye_off)
                }
            } else {
                InlineStatus(R.drawable.ic_sparkles, text.t(TextKeys.s79_what))
                ActionRow {
                    Button(text.t(TextKeys.s79_publish), { onPublish(typed()) }, icon = R.drawable.ic_eye, off = offline)
                    Button(text.t(TextKeys.s79_draft), { onSaveDraft(typed()) }, kind = ButtonKind.SECOND, icon = R.drawable.ic_pencil, off = offline)
                }
            }
        }
    }
}
