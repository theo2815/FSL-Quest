package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * What to do on this screen: an icon and a line of 12 words or fewer (tools/words.py checks the line). It carries the
 * instruction, so the screen works with the character hidden (NFR-23). [centered]: the icon sits above the line, as in
 * an EmptyState, so it never reads as a stray bullet.
 */
@Composable
fun Instruction(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier, centered: Boolean = false) {
    val style = LocalType.current.body.copy(fontSize = Tokens.textLg)
    val mark = modifier.testTag("instruction").semantics(mergeDescendants = true) {}
    if (centered) {
        Column(mark, Arrangement.spacedBy(Tokens.space2), Alignment.CenterHorizontally) {
            Icon(icon, Modifier.size(em(Tokens.textLg)), Tokens.cPrimary)
            BasicText(text, style = style.copy(textAlign = TextAlign.Center))
        }
    } else {
        Row(mark, Arrangement.spacedBy(Tokens.space2)) {
            Icon(icon, Modifier.padding(top = Tokens.space1).size(em(Tokens.textLg)), Tokens.cPrimary)
            BasicText(text, style = style)
        }
    }
}
