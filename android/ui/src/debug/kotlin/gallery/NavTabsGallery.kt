package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar

/**
 * Gallery entry of NavTabs, inside AppFrame (the frame decides bottom tabs, a rail or a wide rail): this page, hover,
 * focus and pressed, standing still; then the rest state of every tab but this page. The second frame's tabs get a
 * TalkBack name with their state (the accessibility check fails on two tabs that sound the same).
 */
@Composable
fun NavTabsGallery(t: Lines) = States {
    Cell("Home this page; Practice hover; Progress focus; Settings pressed") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title")) }, nav = { NavTabs(t("nav.label"), mainTabs(t, current = 0, looks = listOf(null, "hover", "focus", "pressed"))) }) {
                Instruction(R.drawable.ic_map, t("s09.ins"))
            }
        }
    }
    Cell("Progress this page; the others at rest") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title")) }, nav = { NavTabs(t("nav.label"), mainTabs(t, current = 2, name = "rest")) }) {
                Instruction(R.drawable.ic_map, t("s09.ins"))
            }
        }
    }
}
