package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.HoldRing

/** Gallery entry of HoldRing: the time left in seconds, never a percent. On a screen it sits in the CameraFrame. */
@Composable
fun HoldRingGallery(t: Lines) = States {
    Cell("the full window: all sun") { HoldRing(0f, t("s20.time", "s" to 3)) }
    Cell("a third used: the sun part is the time left") { HoldRing(1f / 3, t("s20.time", "s" to 2)) }
    Cell("the last second") { HoldRing(2f / 3, t("s20.time", "s" to 1)) }
}
