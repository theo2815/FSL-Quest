package ph.fslquest.app.features.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// SCR-01 has nothing to show but the three languages, so it takes no state: it works the same offline (as the website's).

/**
 * SCR-01 Text language, the first screen on a fresh install (F-01; FR-15, FR-16, FR-18), the twin of the website's
 * LanguageScreen. One tap picks the text language and goes on; it changes only the words, never the signs.
 */
@Composable
fun LanguageScreen(text: Text, onPick: (Lang) -> Unit) {
    AppFrame(top = { TopBar(text.t(TextKeys.brand)) }) {
        CardScreen(mascot = { Mascot(use = BaoUse.welcome, line = text.t(TextKeys.s01_bubble)) }) {
            Title(text.t(TextKeys.s01_title))
            Instruction(R.drawable.ic_languages, text.t(TextKeys.s01_ins))
            // Three equal choices, each the width of the card: one column at every width, never a row of 2 and 1.
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
                for (lang in Lang.entries) {
                    val (name, sub) = when (lang) {
                        Lang.EN -> TextKeys.lang_en to TextKeys.lang_en_sub
                        Lang.FIL -> TextKeys.lang_fil to TextKeys.lang_fil_sub
                        Lang.CEB -> TextKeys.lang_ceb to TextKeys.lang_ceb_sub
                    }
                    Button(text.t(name), { onPick(lang) }, Modifier.fillMaxWidth(), kind = ButtonKind.SECOND, sub = text.t(sub))
                }
            }
            InlineStatus(R.drawable.ic_settings, text.t(TextKeys.s01_later))
        }
    }
}

/** The card's title, as the website's h2 of the onboarding screens. */
@Composable
internal fun Title(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.display.copy(fontSize = Tokens.text2xl, lineHeight = Tokens.leadingTight.em),
)
