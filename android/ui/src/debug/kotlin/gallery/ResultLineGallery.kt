package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.ResultLine

/** Gallery entry of ResultLine: big and small. */
@Composable
fun ResultLineGallery(t: Lines) = States {
    Cell("big") { ResultLine(t("s57.res", "n" to 7, "total" to 10)) }
    Cell("small") { ResultLine(t("s57.res", "n" to 7, "total" to 10), small = true) }
}
