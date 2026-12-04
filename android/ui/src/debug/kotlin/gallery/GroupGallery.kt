package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType

/** Gallery entry of Group: a section with an icon title and a hint, and a group of choices. */
@Composable
fun GroupGallery(t: Lines) = States {
    Cell("a section with a hint") {
        Group(t("s38.teach"), R.drawable.ic_graduation_cap, hint = t("s38.keep")) { BasicText(t("s38.teacher.text"), style = LocalType.current.body) }
    }
    Cell("a group of choices") {
        Group(t("s38.lang"), R.drawable.ic_languages) { InlineStatus(R.drawable.ic_info, t("s38.fsl"), status = "fsl") }
    }
}
