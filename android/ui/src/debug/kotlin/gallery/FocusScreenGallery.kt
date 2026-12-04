package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Exit
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of FocusScreen, inside AppFrame with a long title: a count, media and words (two columns from 1024 dp
 * of frame), and words only (one column at every width). The repeated buttons get a TalkBack name with their frame.
 */
@Composable
fun FocusScreenGallery(t: Lines) = States {
    val words = @Composable { which: String ->
        BasicText(t("s11.title"), Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.text2xl))
        BasicText(t("s11.fsl"), style = LocalType.current.body)
        Instruction(R.drawable.ic_play, t("s11.ins"))
        ActionRow { Button(t("btn.start"), {}, kind = ButtonKind.GO, icon = R.drawable.ic_play, name = "${t("btn.start")}, $which") }
    }
    Cell("a count, media and words") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = true, "${t("lesson.close")}, media")) }) {
                FocusScreen(
                    head = { ProgressBar(2, 5, t("s12b.count")) },
                    media = {
                        InlineStatus(R.drawable.ic_timer, t("s11.time"))
                        Mascot(line = t("s12.bubble"))
                    },
                ) { words("media") }
            }
        }
    }
    Cell("words only") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = true, "${t("lesson.close")}, words only")) }) {
                FocusScreen { words("words only") }
            }
        }
    }
}
