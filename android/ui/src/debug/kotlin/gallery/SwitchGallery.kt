package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.ui.Switch

/** Gallery entry of Switch: off, on, focus, and off with its reason; the state is said in words beside it. */
@Composable
fun SwitchGallery(t: Lines) = States {
    val words = t("mark.on") to t("mark.off")
    for ((name, start) in listOf("off" to false, "on" to true)) Cell(name) {
        var on by remember { mutableStateOf(start) }
        Switch(t("s38.teacher"), on, { on = it }, words.first, words.second, text = t("s38.teacher.text"))
    }
    Cell("focus") { Switch(t("s74.join"), true, {}, words.first, words.second, interactionSource = still("focus")) }
    Cell("off, with its reason") { Switch(t("s38.teacher"), false, {}, words.first, words.second, text = t("s38.teacher.text"), off = t("s38.needacc")) }
}
