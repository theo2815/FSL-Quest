package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A camera item to check: the student, the work, an exam item's number ([n]; none on a lesson), the sign. Never a video
 * or picture (FR-110).
 * @param status flagged "camera was wrong", with [date], the day the student sent it, as shown; or not passed or skipped.
 */
data class CameraItem(val student: String, val work: WorkName, val sign: TextKey, val status: ItemStatus, val n: Int? = null, val date: String = "")

/**
 * @param flags "Camera was wrong" flags the students sent (FR-110), shown first.
 * @param items missed or skipped camera items, flagged or not (FR-111).
 */
data class FlagsState(val flags: List<CameraItem>, val items: List<CameraItem>)

/** Which list a row is in, for [FlagsScreen]'s onPass. */
enum class FlagList { FLAGS, ITEMS }

private class Line(val student: String, val title: String, val status: Mark, val actions: List<RowAction>)

/**
 * SCR-89 Flags and camera items (F-46; FR-100, FR-110, FR-111, NFR-37), the twin of the website's FlagsScreen: the
 * "camera was wrong" flags first, then the missed or skipped camera items, each list grouped by student so a name shows
 * once in it. A flag holds only the name, the sign and the item, and the page says so; no row offers a video or
 * picture. A flag says it is the student's word, with its date (OS-24). "Passed by teacher" opens SCR-90 and is the
 * visible button; a skipped exam item also has the quiet "Excuse" and "Allow a redo", which only open their confirm
 * (OS-2). Each event gets the row's place in its list. No character here.
 */
@Composable
fun FlagsScreen(
    state: FlagsState,
    text: Text,
    onBack: () -> Unit,
    onPass: (list: FlagList, index: Int) -> Unit,
    onExcuse: (index: Int) -> Unit,
    onRedo: (index: Int) -> Unit,
    onWork: () -> Unit,
    onStudents: () -> Unit,
    onClassSettings: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    val title = text.t(TextKeys.s87_flags)
    AppFrame(
        top = { TopBar(title, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup))) },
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
            if (state.flags.isEmpty() && state.items.isEmpty()) {
                EmptyState(text.t(TextKeys.s89b_title), R.drawable.ic_flag, text.t(TextKeys.s89b_ins), mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s89b_bubble))
                return@SubNav
            }
            fun pass(list: FlagList, i: Int) =
                RowAction(text.t(TextKeys.s61_tpass), R.drawable.ic_circle_check, note = text.t(TextKeys.s89_pass_why), kind = ButtonKind.SECOND) { onPass(list, i) }
            fun line(item: CameraItem) = text.itemLine(item.work.title, item.work.lesson, item.n, item.sign)
            Title(title)
            Instruction(R.drawable.ic_flag, text.t(TextKeys.s89_ins))
            InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s89_only))
            if (state.flags.isNotEmpty()) ItemList(text.t(TextKeys.s89_capflags, Slots.n to state.flags.size), state.flags.mapIndexed { i, f ->
                Line(f.student, line(f), text.itemMark(ItemStatus.FLAGGED).copy(text = text.t(TextKeys.s89_says, Slots.date to f.date)), listOf(pass(FlagList.FLAGS, i)))
            })
            if (state.items.isNotEmpty()) ItemList(text.t(TextKeys.s89_capitems, Slots.n to state.items.size), state.items.mapIndexed { i, item ->
                // Excuse and a redo only on a skipped exam item: a lesson has no score to leave it out of.
                val more = if (item.status == ItemStatus.SKIPPED && item.n != null) listOf(
                    RowAction(text.t(TextKeys.s88b_excuse), R.drawable.ic_eye_off, note = text.t(TextKeys.s88b_excuse_why)) { onExcuse(i) },
                    RowAction(text.t(TextKeys.s88b_redo), R.drawable.ic_refresh_cw, note = text.t(TextKeys.s88b_redo_why)) { onRedo(i) },
                ) else emptyList()
                Line(item.student, line(item), text.itemMark(item.status), listOf(pass(FlagList.ITEMS, i)) + more)
            })
        }
    }
}

/** A list's caption, a heading so TalkBack hears which list a student's card is in, then one card per student. */
@Composable
private fun ItemList(caption: String, lines: List<Line>) {
    BasicText(caption, Modifier.semantics { heading() }, style = LocalType.current.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong))
    for ((student, rows) in lines.groupBy { it.student }) {
        Group(student, R.drawable.ic_user) {
            for (r in rows) ListRow(r.title, flat = true, status = r.status, actions = r.actions)
        }
    }
}
