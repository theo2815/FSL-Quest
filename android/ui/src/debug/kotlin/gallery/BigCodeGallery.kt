package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.BigCode
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.R

/**
 * Gallery entry of BigCode: on, in its box with "Copy code" and "Code tools"; on, bare as in the Code tools sheet; off
 * (struck through and said in words), bare and in its box, where "Copy code" is hidden.
 */
@Composable
fun BigCodeGallery(t: Lines) = States {
    Cell("on, with \"Copy code\"") {
        BigCode(t("tc.code"), label = t("s50.label"), state = t("s73.on"), copy = t("btn.copy")) {
            Button(t("s73.tools"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_key_round)
        }
    }
    Cell("on, bare") { BigCode(t("tc.code"), state = t("s73.on")) }
    Cell("off: struck through, said in words") { BigCode(t("tc.code"), off = true, state = t("s74c.off")) }
    Cell("off, in its box: no \"Copy code\"") { BigCode(t("tc.code"), label = t("s50.label"), off = true, state = t("s74c.off"), copy = t("btn.copy")) }
}
