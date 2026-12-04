package ph.fslquest.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BuilderLayout
import ph.fslquest.ui.Button
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Note
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of BuilderLayout, inside AppFrame with a long title: a long list, the tray and the bar (the bar stays
 * under the list while it scrolls on a phone; from 600 dp of frame the tray and the bar sit beside the list). The sign
 * names are sample values; the pick rows come with ChoiceRow (UB-19).
 */
@Composable
fun BuilderLayoutGallery(t: Lines) = States {
    Cell("a long list, the tray and the bar, 2 picked") {
        Shot {
            AppFrame(top = { TopBar(t("s08.title"), exit = Exit(close = false, t("btn.back"))) }, scrolls = false) {
                BuilderLayout(
                    t("s78.tray"),
                    tray = { Column(verticalArrangement = Arrangement.spacedBy(Tokens.space1)) { for (s in listOf("1. A", "2. B")) BasicText(s, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)) } },
                    bar = {
                        BasicText(t("s78.count2"), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2))
                        Button(t("btn.next"), {}, icon = R.drawable.ic_arrow_right)
                    },
                ) {
                    Instruction(R.drawable.ic_search, t("s78.ins"))
                    Note(t("s78.noupload"))
                    InlineStatus(R.drawable.ic_lock, t("s78.locked"))
                    Group(t("course.alphabet"), R.drawable.ic_tree_palm) {
                        for (sign in 'A'..'L') BasicText("$sign", style = LocalType.current.body)
                    }
                }
            }
        }
    }
}
