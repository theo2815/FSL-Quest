package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.StepParts

/** Gallery entry of StepParts: each part now in turn, so each shows done, now and to do. */
@Composable
fun StepPartsGallery(t: Lines) = States {
    for (now in 0..2) Cell("part ${now + 1} now") { StepParts(t("lesson.parts"), lessonParts(t), now, t("mark.completed")) }
}
