package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BigCode
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Table
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * @param className as typed (FR-20).
 * @param code the 6-character join code (FR-72, FR-73). @param codeOn whether new students can join with it (FR-75).
 * @param offline the teacher can look and copy the code; what changes the server is off and says why (FR-125).
 * @param work class lessons, assigned public lessons and exams, in order. Empty: a just-made class, with the first-time tip.
 */
data class TeachClassState(
    val className: String,
    val code: String,
    val work: List<TeachWork>,
    val codeOn: Boolean = true,
    val offline: Boolean = false,
)

/**
 * SCR-73 Class page, the teacher's (F-35, F-36; FR-73, FR-75, FR-81, FR-86, FR-89, FR-108, FR-125, NFR-32), the twin
 * of the website's TeachClassScreen: the join code in large letters with "Copy code", the ways to add work right after
 * it, and the class's work as a table with how many students are done. Calm: the character only in the first-time tip
 * of a class with no work. [onOpenWork] gets the work's place in the list: its builder or its results; [onCopy] works
 * offline too.
 */
@Composable
fun TeachClassScreen(
    state: TeachClassState,
    text: Text,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onCodeTools: () -> Unit,
    onOpenWork: (index: Int) -> Unit,
    onNewLesson: () -> Unit,
    onAssign: () -> Unit,
    onNewExam: () -> Unit,
    onExport: () -> Unit,
    onStudents: () -> Unit,
    onResults: () -> Unit,
    onClassSettings: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    val chip = if (state.offline) ChipStatus.OFFLINE to text.t(TextKeys.chip_offline) else ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup)
    val off = state.offline
    AppFrame(
        top = { TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = listOf(chip)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        val links = text.sections(Section.WORK) {
            when (it) {
                Section.STUDENTS -> onStudents()
                Section.RESULTS -> onResults()
                else -> onClassSettings()
            }
        }
        SubNav(text.t(TextKeys.s53_sections), links) {
            // One offline line: the top bar's chip already says Offline.
            if (off) Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s73c_ins))
            // The code and the ways to add work come first, so a phone reaches them before the work list.
            BigCode(
                state.code,
                label = text.t(TextKeys.s50_label),
                off = !state.codeOn,
                state = text.t(if (state.codeOn) TextKeys.s73_on else TextKeys.s74c_off),
                copy = text.t(TextKeys.btn_copy),
                onCopy = onCopy,
            ) { Button(text.t(TextKeys.s73_tools), onCodeTools, kind = ButtonKind.SECOND, icon = R.drawable.ic_key_round, off = off) }
            ActionRow {
                Button(text.t(TextKeys.s73_newlesson), onNewLesson, icon = R.drawable.ic_plus, off = off)
                Button(text.t(TextKeys.s73_assign), onAssign, kind = ButtonKind.SECOND, icon = R.drawable.ic_tree_palm, off = off)
                Button(text.t(TextKeys.s73_newexam), onNewExam, kind = ButtonKind.SECOND, icon = R.drawable.ic_list_checks, off = off)
                if (state.work.isNotEmpty()) Button(text.t(TextKeys.s73_export), onExport, kind = ButtonKind.SECOND, icon = R.drawable.ic_download, off = off)
            }
            if (state.work.isNotEmpty()) {
                if (!off) Instruction(R.drawable.ic_pencil, text.t(TextKeys.s73b_ins))
                Table(
                    text.t(TextKeys.s73_work),
                    listOf(TextKeys.s73_h_title, TextKeys.s73_h_type, TextKeys.s73_h_date, TextKeys.s73_h_status, TextKeys.s73_h_prog).map { text.t(it) },
                    state.work.mapIndexed { i, work -> text.workRow(work) { onOpenWork(i) } },
                )
            } else if (!off) {
                EmptyState(
                    text.t(TextKeys.s73a_title), R.drawable.ic_share_2, text.t(TextKeys.s73a_ins),
                    mascotPose = BaoPose.look, mascotLine = text.t(TextKeys.s73a_bubble),
                ) { BasicText(text.t(TextKeys.s73a_none), style = LocalType.current.body) }
            }
        }
    }
}
