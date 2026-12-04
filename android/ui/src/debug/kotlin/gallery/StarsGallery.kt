package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Stars

/** Gallery entry of Stars: 0 to 3 of 3, small and big. */
@Composable
fun StarsGallery(t: Lines) = States {
    Cell("0") { Stars(0, t("s35b.title")) }
    Cell("1") { Stars(1, t("stars.1")) }
    Cell("2") { Stars(2, t("stars.2")) }
    Cell("3") { Stars(3, t("stars.3")) }
    Cell("small") { Stars(2, t("stars.2"), small = true) }
    Cell("big") { Stars(3, t("stars.3"), big = true) }
}
