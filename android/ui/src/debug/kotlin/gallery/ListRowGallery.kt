package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Group
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.Stars
import ph.fslquest.ui.Tone

/**
 * Gallery entry of ListRow: the whole row as one control (rest, hover, focus, pressed), off with its reason, a teacher's
 * row, plain rows with a status, a button, quiet row buttons each with its line, flat rows inside a card, and a lesson
 * row with its stars inside. The four looks show four rows, so no two rows sound the same.
 */
@Composable
fun ListRowGallery(t: Lines) = States {
    val notStarted = Mark(R.drawable.ic_circle, t("mark.notstarted"), status = "not-started")
    Cell("rest: the whole row opens") { ListRow(t("cl.l1"), icon = R.drawable.ic_book_open, notes = listOf(t("s53.l1.meta", "date" to "Dec 5")), status = notStarted, onOpen = {}) }
    for ((look, date) in listOf("hover" to "Dec 6", "focus" to "Dec 7", "pressed" to "Dec 9")) Cell(look) {
        ListRow(t("cl.l1"), icon = R.drawable.ic_book_open, notes = listOf(t("s53.l1.meta", "date" to date)), status = notStarted, onOpen = {}, interactionSource = still(look))
    }
    Cell("late") {
        ListRow(
            t("cl.l2"), icon = R.drawable.ic_book_open, notes = listOf(t("s53.l2.meta", "date" to "Nov 30")), onOpen = {},
            status = Mark(R.drawable.ic_triangle_exclamation_point, t("s53.late"), Tone.MISS, "late"),
        )
    }
    Cell("stars inside the row") { ListRow(t("s36.r2"), onOpen = {}, below = { Stars(2, t("stars.2"), small = true) }) }
    Cell("off, with its reason") {
        ListRow(
            t("cl.e1"), icon = R.drawable.ic_list_checks, notes = listOf(t("s53.e1.meta", "date" to "Dec 8, 9:00 AM")), off = true,
            status = Mark(R.drawable.ic_download, t("s10.need"), status = "not-downloaded"),
        )
    }
    Cell("a way to practise") { ListRow(t("s36.shuffle"), icon = R.drawable.ic_sparkles, text = t("s36.shuffle.text"), notes = listOf(t("s36.nopoints")), onOpen = {}) }
    Cell("a teacher's row") {
        ListRow(
            t("cl.l1"), icon = R.drawable.ic_book_open, calm = true, notes = listOf(t("s53.l1.meta", "date" to "Dec 5")), onOpen = {},
            status = Mark(R.drawable.ic_eye, t("s73b.l1.st"), status = "published"),
        )
    }
    Cell("an item with a status") { ListRow(t("s58.i1", "n" to 3), status = Mark(R.drawable.ic_x, t("s13.miss", "answer" to "B"), Tone.MISS, "miss")) }
    Cell("with a button") {
        ListRow(t("s58.i4", "n" to 4, "sign" to "A"), status = Mark(R.drawable.ic_x, t("mark.notpassed"), Tone.MISS, "not-passed")) {
            Button(t("s57.flag"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_flag)
        }
    }
    Cell("a visible row button and two quiet ones, each with its line") {
        ListRow(
            t("s58.i4", "n" to 5, "sign" to "C"), status = Mark(R.drawable.ic_camera_off, t("s58.skipped"), Tone.MISS, "skipped"),
            actions = listOf(
                RowAction(t("s61.tpass"), R.drawable.ic_circle_check, note = t("s89.pass.why"), kind = ButtonKind.SECOND),
                RowAction(t("s88b.excuse"), R.drawable.ic_eye_off, note = t("s88b.excuse.why")),
                RowAction(t("s88b.redo"), R.drawable.ic_refresh_cw, note = t("s88b.redo.why")),
            ),
        )
    }
    Cell("flat: rows inside a card, a line above each") {
        Group(t("cl.e1"), R.drawable.ic_list_checks) {
            ListRow(
                t("s58.i4", "n" to 4, "sign" to "A"), flat = true, notes = listOf(t("s61.tpass.why")),
                status = Mark(R.drawable.ic_circle_check, t("s61.tpass"), Tone.RIGHT, "teacher-pass"),
            )
            ListRow(t("s58.i4", "n" to 6, "sign" to "E"), flat = true, status = Mark(R.drawable.ic_circle_dashed, t("s61.excused"), status = "excused"))
        }
    }
}
