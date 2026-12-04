package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.Table
import ph.fslquest.ui.TableBar
import ph.fslquest.ui.TableCell
import ph.fslquest.ui.TableRow
import ph.fslquest.ui.Tone

/**
 * Gallery entry of Table: a real table from 600 dp of its width, one card per row under that, so the 360 dp picture
 * shows the cards and the 1024 dp one the table. Row buttons that share words get a TalkBack name with their row, as a
 * screen gives them.
 */
@Composable
fun TableGallery(t: Lines) = States {
    val students = listOf("tc.ana" to "tc.d20", "tc.bea" to "tc.d20", "tc.jun" to "tc.d21").map { (name, joined) ->
        val remove = RowAction(t("btn.remove"), R.drawable.ic_user_minus, warn = true, note = t("s75.remove.why"), name = "${t("btn.remove")}, ${t(name)}")
        TableRow(t(name), listOf(TableCell(t(joined)), TableCell(actions = listOf(remove), beside = true)))
    }
    val best = { n: Int -> listOf(Mark(R.drawable.ic_trophy, t("s57.res", "n" to n, "total" to 10), status = "best")) }
    val results = listOf(
        TableRow(t("tc.ana"), listOf(
            TableCell(t("tr.a1of2", "n" to 1, "total" to 2)), TableCell(marks = best(8)),
            TableCell(
                marks = listOf(Mark(R.drawable.ic_camera_off, t("s87.skip1", "n" to 1), status = "skipped")),
                actions = listOf(RowAction(t("s88.open"), R.drawable.ic_eye, name = "${t("s88.open")}, ${t("tc.ana")}")),
            ),
        )),
        TableRow(t("tc.bea"), listOf(TableCell(t("tr.a1of2", "n" to 2, "total" to 2)), TableCell(marks = best(9)), TableCell(""))),
        TableRow(t("tc.jun"), listOf(
            TableCell(t("tr.a1of2", "n" to 1, "total" to 2)),
            TableCell(marks = best(7), actions = listOf(RowAction(t("s87.skip1", "n" to 1), R.drawable.ic_camera_off))),
            TableCell(""),
        )),
    )
    val items = listOf(TableRow(t("tc.jun"), listOf(
        TableCell(marks = listOf(Mark(R.drawable.ic_camera_off, t("s58.skipped"), status = "skipped"))),
        TableCell(actions = listOf(
            RowAction(t("s88b.excuse"), R.drawable.ic_eye_off), RowAction(t("s88b.redo"), R.drawable.ic_refresh_cw),
            RowAction(t("s61.tpass"), R.drawable.ic_circle_check),
        )),
    )))
    val title = t("s53.a1", "course" to t("course.everyday"), "n" to 3)
    val work = listOf(TableRow(title, listOf(
        TableCell(t("s73.t.assigned")), TableCell(t("s73.d.due", "date" to t("tc.d27"))),
        TableCell(marks = listOf(Mark(R.drawable.ic_eye, t("s73.st.asg"), status = "assigned"), Mark(R.drawable.ic_timer, t("s73.late"), Tone.MISS, "overdue"))),
        TableCell(bar = TableBar(3, 5, t("s73.done", "n" to 3, "total" to 5)), actions = listOf(RowAction(t("s88.open"), R.drawable.ic_arrow_right, name = "${t("s88.open")}, $title"))),
    )))
    Cell("with a row button and its line, beside the name in the card") { Table(t("s71.c1.n"), listOf(t("s75.h.name"), t("s75.h.joined"), t("s75.h.act")), students) }
    Cell("with states, an empty cell, and a row button under its score") {
        Table(t("s71.c1.n"), listOf(t("s87.h.student"), t("s88.h.att"), t("s88.h.best"), t("s88.h.notes")), results)
    }
    Cell("with a count bar") { Table(t("s73.work"), listOf(t("s73.h.title"), t("s73.h.type"), t("s73.h.date"), t("s73.h.status"), t("s73.h.prog")), work) }
    Cell("with several row buttons") { Table(t("s87.flags"), listOf(t("s87.h.student"), t("s89.h.item"), t("s88.h.act")), items) }
}
