package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.ui.Disclosure
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType

/** Gallery entry of Disclosure: closed, open, and focus; only the open one shows its content. */
@Composable
fun DisclosureGallery(t: Lines) = States {
    // Each cell counts other students, so no two lines say the same to TalkBack.
    for ((name, open, n) in listOf(Triple("closed", false, 2), Triple("open", true, 3))) Cell(name) {
        Disclosure(t("s87.more", "n" to n), icon = R.drawable.ic_users, startOpen = open) { BasicText(t("s87.only"), style = LocalType.current.body) }
    }
    Cell("focus") {
        Disclosure(t("s87.more", "n" to 4), icon = R.drawable.ic_users, interactionSource = still("focus")) { BasicText(t("s87.only"), style = LocalType.current.body) }
    }
}
