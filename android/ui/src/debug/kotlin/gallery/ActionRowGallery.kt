package ph.fslquest.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of ActionRow: one, two and three buttons, two that fit (each starts from its own words' width), then the
 * sticky bar under a list that scrolls above it. The letters are sample values. A button whose words stand twice gets
 * a TalkBack name with its state.
 */
@Composable
fun ActionRowGallery(t: Lines) = States {
    Cell("one") { ActionRow { Button(t("btn.start"), {}, kind = ButtonKind.GO) } }
    Cell("two") { ActionRow { Button(t("btn.continue"), {}); Button(t("btn.notnow"), {}, kind = ButtonKind.QUIET, name = "${t("btn.notnow")}, two") } }
    Cell("fit") { ActionRow(fit = true) { Button(t("btn.signup"), {}, kind = ButtonKind.GO, icon = R.drawable.ic_log_in); Button(t("btn.notnow"), {}, kind = ButtonKind.QUIET) } }
    Cell("three") {
        ActionRow {
            Button(t("btn.tryagain"), {}, icon = R.drawable.ic_refresh_cw)
            Button(t("btn.skip"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_skip_forward, name = "${t("btn.skip")}, three")
            Button(t("btn.tohome"), {}, kind = ButtonKind.QUIET)
        }
    }
    Cell("sticky") {
        Column(Modifier.height(320.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Tokens.space4)) {
                for (letter in 'A'..'P') BasicText("$letter", style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
            }
            ActionRow(sticky = true) {
                Button(t("btn.start"), {}, kind = ButtonKind.GO, icon = R.drawable.ic_play, name = "${t("btn.start")}, sticky")
                Button(t("btn.skip"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_skip_forward)
            }
        }
    }
}
