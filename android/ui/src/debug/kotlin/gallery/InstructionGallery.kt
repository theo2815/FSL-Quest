package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R

/** Gallery entry of Instruction: an icon and a line of 12 words or fewer; and centred, as an EmptyState shows it. */
@Composable
fun InstructionGallery(t: Lines) = States {
    Cell("rest") { Instruction(R.drawable.ic_play, t("s35b.ins")) }
    Cell("rest") { Instruction(R.drawable.ic_refresh_cw, t("s22.ins")) }
    Cell("rest") { Instruction(R.drawable.ic_download, t("s92.ins")) }
    Cell("centred") { Instruction(R.drawable.ic_star, t("s35b.ins"), centered = true) }
}
