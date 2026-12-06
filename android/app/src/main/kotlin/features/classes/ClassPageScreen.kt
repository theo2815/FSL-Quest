package ph.fslquest.app.features.classes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.theme.Tokens

/**
 * A piece of class work (FR-81): its kind, its name, a date and its state. A class lesson or an exam has its [title] as
 * the teacher typed it (FR-20); an assigned public lesson has its course and number ([lesson]).
 * @param date the due date, the open time of an exam, or the day it was done, as it is shown.
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 */
data class ClassWork(val kind: WorkKind, val status: WorkStatus, val date: String, val title: String = "", val lesson: PublicLesson? = null)

/**
 * @param className the class name as typed (FR-20).
 * @param downloaded the class work is on this device (FR-124). Not yet: each item needs internet once and cannot open.
 * @param leaderboard the teacher left the leaderboard on (FR-107): its link shows.
 * @param work empty: nothing published yet.
 */
data class ClassPageState(
    val className: String,
    val teacher: String,
    val work: List<ClassWork>,
    val offline: Boolean = false,
    val downloaded: Boolean = true,
    val leaderboard: Boolean = true,
)

/**
 * SCR-53 Class page, the student's (F-26 to F-28; FR-80, FR-81, FR-85, FR-107, FR-124, FR-125), the twin of the
 * website's ClassPageScreen: class lessons, assigned lessons and exams, each with its date and state. The section links
 * are page links, not tabs. Not downloaded yet: each item needs internet once. Leaving needs internet, so offline it is
 * off and says so. [onOpenWork] gets the work's place in the list: a lesson opens SCR-54, an exam SCR-55; [onLeave]
 * opens the SCR-63 confirm (FR-80).
 */
@Composable
fun ClassPageScreen(
    state: ClassPageState,
    text: Text,
    onBack: () -> Unit,
    onOpenWork: (index: Int) -> Unit,
    onLeaderboard: () -> Unit,
    onResults: () -> Unit,
    onLeave: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    val chips = when {
        state.offline -> listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline))
        state.downloaded && state.work.isNotEmpty() -> listOf(ChipStatus.READY_OFFLINE to text.t(TextKeys.s52_ready))
        else -> emptyList()
    }
    AppFrame(
        top = { TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        InlineStatus(R.drawable.ic_graduation_cap, text.t(TextKeys.s52_by, Slots.name to state.teacher))
        if (state.downloaded && state.work.isNotEmpty()) {
            val links = text.sections(Section.WORK, state.leaderboard) { if (it == Section.BOARD) onLeaderboard() else onResults() }
            SubNav(text.t(TextKeys.s53_sections), links) { Work(state, text, onOpenWork) }
        } else {
            Work(state, text, onOpenWork)
        }
        // Leaving is rare and has its own confirm (SCR-63): a quiet button at the very bottom, never inside the work list.
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            Button(text.t(TextKeys.s53_leave), onLeave, kind = ButtonKind.QUIET, icon = R.drawable.ic_log_out, off = state.offline)
            if (state.offline) {
                InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s39e_need), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
            }
        }
    }
}

/** The work list, 1 column on a phone and 2 from 600 dp of the frame, or why it is empty. */
@Composable
private fun Work(state: ClassPageState, text: Text, onOpenWork: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Tokens.space4)) {
    when {
        !state.downloaded -> Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s53c_ins))
        state.work.isNotEmpty() -> Instruction(R.drawable.ic_play, text.t(TextKeys.s53_ins))
        else -> EmptyState(
            text.t(TextKeys.s53b_title), R.drawable.ic_refresh_cw, text.t(TextKeys.s53b_ins),
            mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s53b_bubble),
        )
    }
    if (state.work.isNotEmpty()) OptionGrid(state.work.mapIndexed { i, work ->
        @Composable {
            ListRow(
                work.lesson?.let { text.publicLesson(it.course, it.n) } ?: work.title,
                icon = work.kind.icon,
                notes = listOf(text.workLine(work.kind, work.status, work.date)),
                status = text.rowMark(work, state.downloaded),
                off = !state.downloaded,
                onOpen = if (state.downloaded) ({ onOpenWork(i) }) else null,
            )
        }
    })
}

/** A row's state. An exam must be on the device before it opens (FR-96), so its row says whether it is. */
private fun Text.rowMark(work: ClassWork, downloaded: Boolean): Mark {
    val exam = work.kind == WorkKind.EXAM && work.status != WorkStatus.COMPLETED
    if (!downloaded) {
        return Mark(R.drawable.ic_download, t(if (exam) TextKeys.s53c_exam else TextKeys.s10_need), Tone.OFFLINE, ChipStatus.NEEDS_INTERNET.mark)
    }
    val mark = workMark(work.status)
    return if (exam) mark.copy(text = t(TextKeys.s53_e1_dl, Slots.mark to mark.text)) else mark
}
