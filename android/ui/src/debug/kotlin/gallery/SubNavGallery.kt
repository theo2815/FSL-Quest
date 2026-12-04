package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.R
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.TopBar

/**
 * Gallery entry of SubNav, inside AppFrame with a long title: a teacher's class page with its content (a side list
 * from 1024 dp of frame), and a student's class page links on their own.
 */
@Composable
fun SubNavGallery(t: Lines) = States {
    Cell("with its content: Work is this page") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = false, "${t("btn.back")}, teacher")) }) {
                SubNav(
                    t("s53.sections"),
                    listOf(
                        NavItem(t("s73.work"), R.drawable.ic_clipboard_list, current = true),
                        NavItem(t("s73.students"), R.drawable.ic_users),
                        NavItem(t("s73.results"), R.drawable.ic_trophy),
                        NavItem(t("s73.tools"), R.drawable.ic_key_round),
                    ),
                ) {
                    Instruction(R.drawable.ic_clipboard_list, t("s53.ins"))
                    InlineStatus(R.drawable.ic_lock_open, t("s73.on"))
                }
            }
        }
    }
    Cell("the links alone: Leaderboard is this page") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = false, "${t("btn.back")}, student")) }) {
                SubNav(
                    t("s53.sections"),
                    listOf(
                        NavItem(t("s53.work"), R.drawable.ic_clipboard_list),
                        NavItem(t("s53.board"), R.drawable.ic_trophy, current = true),
                        NavItem(t("s53.results"), R.drawable.ic_list_checks),
                    ),
                )
            }
        }
    }
}
