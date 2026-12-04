package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.StepParts
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType

/**
 * Gallery entry of AppFrame, each with a long title: a main screen (tabs, a side panel, a chip), a lesson screen (no
 * tabs, close, the lesson parts), and a bar that stays under content that scrolls. Each frame takes its layout from its
 * own width: bottom tabs at 360 dp, a rail at 1024 dp (the frame is 992 dp wide there), the side panel beside the
 * content from 1024 dp of frame. The letters are sample values.
 */
@Composable
fun AppFrameGallery(t: Lines) = States {
    Cell("a main screen: tabs, a side panel, a chip") {
        Shot {
            AppFrame(
                top = { TopBar(t("s08.title"), chips = listOf(ChipStatus.ON_PHONE to t("chip.onphone"))) },
                nav = { NavTabs(t("nav.label"), mainTabs(t, current = 0)) },
                side = { Mascot(line = t("s09.bubble")) },
            ) {
                Instruction(R.drawable.ic_map, t("s09.ins"))
                InlineStatus(R.drawable.ic_info, t("s02.lead"))
            }
        }
    }
    Cell("a lesson screen: no tabs, close") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = true, t("lesson.close"))) { StepParts(t("lesson.parts"), lessonParts(t), 0, t("mark.completed")) } }) {
                Instruction(R.drawable.ic_play, t("s12.ins"))
            }
        }
    }
    Cell("a bar that stays under content that scrolls") {
        Shot(400.dp) {
            AppFrame(
                top = { TopBar(t("s08.title")) },
                bar = { ActionRow(sticky = true) { Button(t("btn.start"), {}, kind = ButtonKind.GO, icon = R.drawable.ic_play) } },
            ) {
                Instruction(R.drawable.ic_play, t("s12.ins"))
                for (letter in 'A'..'P') BasicText("$letter", style = LocalType.current.body)
            }
        }
    }
}
