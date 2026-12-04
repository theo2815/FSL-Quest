package ph.fslquest.app.features.certificate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.RewardBurst
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param title the top bar's title: the Final Quest that gave it, such as "Final Quest · FSL Alphabet".
 * @param name the user's name, as they confirmed it (FR-06). Shown as typed.
 * @param card the course card's name (FR-62: one certificate per card).
 * @param covered what the card covered.
 * @param date the date it was given, already written in the text language by the app.
 */
data class CertificateState(val title: TextKey, val name: String, val card: TextKey, val covered: TextKey, val date: String)

/**
 * SCR-32 Certificate of Completion (F-18; FR-06, FR-60 to FR-62), the twin of the website's CertificateScreen: its four
 * parts, the name, the date, what the card covered and the line that it marks completion, not FSL proficiency. It never
 * says "proficient", "fluent" or "certified". The character stands beside it, never on it. The burst celebrates it
 * (still under reduced motion). Saving it as a file (SCR-34) is Later. [onContinue] goes back Home.
 */
@Composable
fun CertificateScreen(state: CertificateState, text: Text, onClose: () -> Unit, onContinue: () -> Unit) {
    val body = LocalType.current.body.copy(textAlign = TextAlign.Center)
    val display = LocalType.current.display.copy(textAlign = TextAlign.Center, lineHeight = Tokens.leadingTight.em)
    AppFrame(top = { TopBar(text.t(state.title), exit = Exit(close = true, text.t(TextKeys.fq_close), onClose)) }) {
        CardScreen(mascot = { Mascot(use = BaoUse.quest_passed, line = text.t(TextKeys.s32_bubble)) }) {
            RewardBurst(text.t(TextKeys.s32_word), icon = R.drawable.ic_graduation_cap)
            // The paper: the words centred, in the order the website reads them.
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2)) {
                Line(text.t(TextKeys.brand), body.copy(color = Tokens.cPrimary, fontWeight = Tokens.weightStrong))
                BasicText(text.t(TextKeys.cert_title), Modifier.fillMaxWidth().semantics { heading() }, style = display.copy(fontSize = Tokens.text2xl))
                Line(text.t(TextKeys.cert_given), body)
                Line(state.name, display.copy(fontSize = Tokens.text3xl))
                Line(lead(text.t(TextKeys.cert_for), text.t(state.card), SpanStyle(fontWeight = Tokens.weightStrong)), body)
                Line(text.t(state.covered), body)
                Line(lead(text.t(TextKeys.cert_datelabel), state.date, null, SpanStyle(color = Tokens.cText2)), body)
                // The rule's line, as big and as dark as the date (OS-13).
                Line(text.t(TextKeys.cert_line), body)
            }
            Instruction(R.drawable.ic_house, text.t(TextKeys.s32_ins))
            ActionRow { Button(text.t(TextKeys.btn_continue), onContinue, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
        }
    }
}

@Composable
private fun Line(words: String, style: TextStyle) = BasicText(words, Modifier.fillMaxWidth(), style = style)

@Composable
private fun Line(words: AnnotatedString, style: TextStyle) = BasicText(words, Modifier.fillMaxWidth(), style = style)

/** Two parts of one line, as the website's "for completing the course **FSL Alphabet**", each in its own look. */
private fun lead(first: String, second: String, secondStyle: SpanStyle?, firstStyle: SpanStyle? = null) = buildAnnotatedString {
    if (firstStyle != null) withStyle(firstStyle) { append(first) } else append(first)
    append(" ")
    if (secondStyle != null) withStyle(secondStyle) { append(second) } else append(second)
}
