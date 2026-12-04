package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.NextStep
import ph.fslquest.ui.R

/** Gallery entry of NextStep: a label, the lesson's name and the game button; start and continue. */
@Composable
fun NextStepGallery(t: Lines) = States {
    Cell("start") { NextStep(t("s09.next"), t("s09.next.name"), t("btn.start"), {}) }
    Cell("continue") { NextStep(t("s09.next"), t("s53.a1", "course" to t("course.everyday"), "n" to 3), t("btn.continue"), {}, icon = R.drawable.ic_arrow_right) }
}
