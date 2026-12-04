package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.R

/** Gallery entry of EmptyState: with the character, and without it. */
@Composable
fun EmptyStateGallery(t: Lines) = States {
    Cell("with the character") {
        EmptyState(t("s35b.title"), R.drawable.ic_star, t("s35b.ins"), mascotPose = "rest", mascotLine = t("s35b.bubble")) {
            Button(t("btn.start"), {}, kind = ButtonKind.GO)
        }
    }
    Cell("without it") {
        EmptyState(t("s53b.title"), R.drawable.ic_refresh_cw, t("s53b.ins")) { Button(t("btn.tohome"), {}, kind = ButtonKind.SECOND) }
    }
}
