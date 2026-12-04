package ph.fslquest.app.features.teach

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.Switch
import ph.fslquest.ui.TopBar

/**
 * @param className as typed (FR-20).
 * @param leaderboard the class leaderboard is on; it starts on (FR-107). Off, it is hidden for every student in the class.
 */
data class ClassSettingsState(val className: String, val leaderboard: Boolean = true)

/**
 * SCR-91 Class settings, the leaderboard switch (F-47, F-29; FR-106, FR-107), the twin of the website's
 * ClassSettingsScreen: it starts on, and says its state in words. While on, "Open leaderboard" shows the teacher the
 * students' SCR-59; off, it is hidden for every student, and the screen says so. The join code tools are SCR-74.
 */
@Composable
fun ClassSettingsScreen(
    state: ClassSettingsState,
    text: Text,
    onBack: () -> Unit,
    onLeaderboard: (on: Boolean) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onCodeTools: () -> Unit,
    onWork: () -> Unit,
    onStudents: () -> Unit,
    onResults: () -> Unit,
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
        val links = text.sections(Section.SETTINGS) {
            when (it) {
                Section.WORK -> onWork()
                Section.STUDENTS -> onStudents()
                else -> onResults()
            }
        }
        SubNav(text.t(TextKeys.s53_sections), links) {
            Instruction(R.drawable.ic_settings, text.t(TextKeys.s91_ins))
            Group(text.t(TextKeys.s91_group), R.drawable.ic_trophy) {
                Switch(text.t(TextKeys.s91_board), state.leaderboard, onLeaderboard, text.t(TextKeys.mark_on), text.t(TextKeys.mark_off), text = text.t(TextKeys.s91_board_text))
                if (state.leaderboard) {
                    // In an ActionRow, so on a tablet it stops at the row's width, never a banner across the card.
                    ActionRow { Button(text.t(TextKeys.s91_openboard), onOpenLeaderboard, kind = ButtonKind.SECOND, icon = R.drawable.ic_trophy) }
                } else {
                    InlineStatus(R.drawable.ic_eye_off, text.t(TextKeys.s91b_hidden), status = TeachMark.HIDDEN.mark)
                }
            }
            Group(text.t(TextKeys.s91_code), R.drawable.ic_key_round) {
                ActionRow { Button(text.t(TextKeys.s73_tools), onCodeTools, kind = ButtonKind.SECOND, icon = R.drawable.ic_key_round) }
            }
        }
    }
}
