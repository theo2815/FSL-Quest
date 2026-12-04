package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R

/**
 * Gallery entry of Mascot: the labelled box of a few poses, beside a line, small, and small beside a longer line. Hidden:
 * the gallery's "Character off" link. The art comes with CH-11C. The instruction and the button under it stay when the
 * character is hidden (NFR-23).
 */
@Composable
fun MascotGallery(t: Lines) = States {
    for (pose in listOf("standing", "rest", "look", "hooray")) Cell(pose) { Mascot(pose = pose) }
    Cell("with a line") { Mascot(pose = "rest", line = t("s35b.bubble")) }
    Cell("small") { Mascot(pose = "hooray", line = t("s21.bubble"), small = true) }
    Cell("small, beside a longer line") { Mascot(pose = "look", line = t("s87b.bubble"), small = true) }
    Cell("the words and the action stay when the character is hidden") {
        Instruction(R.drawable.ic_play, t("s35b.ins"))
        Button(t("btn.tryagain"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_play)
    }
}
