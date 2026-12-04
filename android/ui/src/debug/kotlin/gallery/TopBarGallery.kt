package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.StepParts
import ph.fslquest.ui.TimeLeft
import ph.fslquest.ui.TopBar

/**
 * Gallery entry of TopBar, each with a long title, at the width it has as in a frame: the title alone; back and 2
 * chips; close and the lesson parts; the exam countdown and its bar; the last minute.
 */
@Composable
fun TopBarGallery(t: Lines) = States {
    Cell("a title") { AsInFrame { TopBar(t("s08.title")) } }
    Cell("back and 2 chips") {
        AsInFrame {
            TopBar(t("s08.title"), exit = Exit(close = false, t("btn.back")), chips = listOf(ChipStatus.OFFLINE to t("chip.offline"), ChipStatus.WAITING to t("chip.waiting")))
        }
    }
    Cell("close and the lesson parts") {
        AsInFrame { TopBar(t("s08.title"), exit = Exit(close = true, t("lesson.close"))) { StepParts(t("lesson.parts"), lessonParts(t), 1, t("mark.completed")) } }
    }
    Cell("the exam countdown") {
        AsInFrame { TopBar(t("s08.title"), chips = listOf(ChipStatus.TIME_LEFT to t("s56.time", "time" to "12:40")), time = TimeLeft(760, 1200, t("s56.timebar"))) }
    }
    Cell("the last minute") {
        AsInFrame { TopBar(t("s08.title"), chips = listOf(ChipStatus.LAST_MINUTE to t("s56.time", "time" to "0:58")), time = TimeLeft(58, 1200, t("s56.timebar"))) }
    }
}
