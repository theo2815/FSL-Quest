package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.StatusChip

/** Gallery entry of ProgressBar: a count, course progress (0, 40 and 100), and the exam's time left under its chip. */
@Composable
fun ProgressBarGallery(t: Lines) = States {
    Cell("a count") { ProgressBar(2, 5, t("s12b.count")) }
    for (n in listOf(0, 40, 100)) Cell("course progress, $n") { ProgressBar(n, 100, t("s35.p", "n" to n)) }
    Cell("time left, under its chip") {
        StatusChip(ChipStatus.TIME_LEFT, t("s56.time", "time" to "12:40"))
        ProgressBar(760, 1200, t("s56.timebar"), time = true)
    }
}
