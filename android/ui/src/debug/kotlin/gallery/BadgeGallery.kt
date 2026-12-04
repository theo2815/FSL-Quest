package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Badge

/** Gallery entry of Badge: earned and not yet. */
@Composable
fun BadgeGallery(t: Lines) = States {
    Cell("earned") { Badge(true, t("badge.first"), t("badge.first.rule"), t("badge.earned")) }
    Cell("not yet") { Badge(false, t("badge.camera"), t("badge.camera.rule"), t("badge.notyet")) }
}
