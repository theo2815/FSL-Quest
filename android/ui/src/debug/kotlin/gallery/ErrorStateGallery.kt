package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.R

/** Gallery entry of ErrorState: with one button, with two, and with none. */
@Composable
fun ErrorStateGallery(t: Lines) = States {
    Cell("one button") { ErrorState(t("s18b.title"), t("s18b.msg")) { Button(t("btn.tryagain"), {}, icon = R.drawable.ic_refresh_cw) } }
    Cell("two buttons") {
        ErrorState(t("s18b.title"), t("s18b.msg"), icon = R.drawable.ic_wifi_off) {
            Button(t("btn.tryagain"), {}, icon = R.drawable.ic_refresh_cw, name = "${t("btn.tryagain")}, two buttons")
            Button(t("btn.tohome"), {}, kind = ButtonKind.QUIET)
        }
    }
    Cell("no button: the page gives the way forward") { ErrorState(t("s18b.title"), t("s18b.msg")) }
}
