package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind

/** Gallery entry of Note: every kind. */
@Composable
fun NoteGallery(t: Lines) = States {
    Cell("plain") { Note(t("s23.later")) }
    Cell("plain, with a head") { Note(t("s22.hint.slower"), head = t("s22.hint.label")) }
    Cell("common mistake") { Note(t("reviewer.words"), kind = NoteKind.MISTAKE, head = t("note.mistake")) }
    Cell("right") { Note(t("s21.line", "sign" to "A"), kind = NoteKind.RIGHT, head = t("s21.word")) }
    Cell("the teacher's note") { Note(t("cl.note"), kind = NoteKind.TEACHER, head = t("s54.note.h")) }
    Cell("the personal-data reminder") { Note(t("s92.remind"), kind = NoteKind.PRIVATE) }
    Cell("the under-18 line") { Note(t("s03.under18"), kind = NoteKind.UNDER18) }
}
