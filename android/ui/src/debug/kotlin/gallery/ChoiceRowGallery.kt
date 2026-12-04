package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.Group
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R

/**
 * Gallery entry of ChoiceRow: one of many and many of many; rest, focus, chosen, off with its reason, a second line.
 * The gallery holds the picks, as a screen's state would, so they can be tapped.
 */
@Composable
fun ChoiceRowGallery(t: Lines) = States {
    Cell("one of many: chosen, rest") {
        var lang by remember { mutableIntStateOf(0) }
        Group(t("s38.lang"), R.drawable.ic_languages) {
            listOf("lang.en", "lang.fil", "lang.ceb").forEachIndexed { i, key -> ChoiceRow(t(key), lang == i, { lang = i }) }
        }
    }
    Cell("focus") { ChoiceRow(t("s81.l3"), false, {}, interactionSource = still("focus")) }
    Cell("many of many: chosen") {
        var on by remember { mutableStateOf(true) }
        ChoiceRow(t("sg.teacher"), on, { on = it }, many = true)
    }
    Cell("with a second line") {
        var on by remember { mutableStateOf(false) }
        ChoiceRow(t("sg.teacher"), on, { on = it }, many = true, sub = Mark(R.drawable.ic_lock, t("s78.locked"), status = "locked"))
    }
    Cell("off, with its reason") {
        ChoiceRow(t("s81.l3"), false, {}, off = true, sub = Mark(R.drawable.ic_circle_check, t("s81b.already"), status = "assigned"))
    }
}
