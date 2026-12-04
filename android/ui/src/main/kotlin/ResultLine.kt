package ph.fslquest.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** A result as a count ("7 of 10 right"), never a percent (FR-52, FR-102). */
@Composable
fun ResultLine(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    BasicText(text, modifier, style = LocalType.current.display.copy(fontSize = if (small) Tokens.textXl else Tokens.text3xl, lineHeight = Tokens.leadingTight.em))
}
