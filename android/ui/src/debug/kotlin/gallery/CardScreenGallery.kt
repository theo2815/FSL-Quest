package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of CardScreen, inside AppFrame with a long title: with the character (beside the card from 1024 dp of
 * frame) and without it. The repeated buttons get a TalkBack name with their frame.
 */
@Composable
fun CardScreenGallery(t: Lines) = States {
    val card = @Composable { which: String ->
        BasicText(t("s04.title"), Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.text2xl))
        Instruction(R.drawable.ic_pencil, t("s04.ins"))
        BasicText(t("s04.why"), style = LocalType.current.body)
        ActionRow { Button(t("s04.save"), {}, icon = R.drawable.ic_check, name = "${t("s04.save")}, $which") }
    }
    for ((which, character) in listOf("with the character" to true, "without the character" to false)) Cell(which) {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = false, "${t("btn.back")}, $which")) }) {
                CardScreen(mascot = if (character) ({ Mascot(line = t("s08.bubble")) }) else null) { card(which) }
            }
        }
    }
}
