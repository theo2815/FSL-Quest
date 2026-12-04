package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CameraStep
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType

/**
 * Gallery entry of SkipForNow, each in a CameraStep (which always draws it): plain, hover, focus, pressed; with a second
 * line; with a note said first; as the main button; in the sticky bar beside the step's button (AF-6). There is no off
 * state to show. Each skip is named with its state, so none sound the same.
 */
@Composable
fun SkipForNowGallery(t: Lines) = States {
    val skip = t("btn.skip")
    val body = LocalType.current.body
    Cell("plain") { CameraStep(skip, {}, name = "$skip, plain") { BasicText(t("s18a.ins"), style = body) } }
    for (look in listOf("hover", "focus", "pressed")) Cell(look) {
        CameraStep(skip, {}, interactionSource = still(look), name = "$skip, $look") { BasicText(t("s18a.ins"), style = body) }
    }
    Cell("with a second line") { CameraStep(skip, {}, sub = t("s56.skipsub")) { BasicText(t("s56f.msg"), style = body) } }
    Cell("with the note said first") {
        CameraStep(skip, {}, sub = t("s30.skipsub"), note = t("s30.note")) { BasicText(t("s19.word", "sign" to "K"), style = body) }
    }
    Cell("as the main button") { CameraStep(skip, {}, main = true, name = "$skip, main") { BasicText(t("s18b.ins"), style = body) } }
    Cell("in the sticky bar, with the step's button") {
        CameraStep(skip, {}, name = "$skip, bar", actions = { Button(t("btn.start"), {}, kind = ButtonKind.GO, icon = R.drawable.ic_play) }) {
            BasicText(t("s19.ins"), style = body)
        }
    }
}
