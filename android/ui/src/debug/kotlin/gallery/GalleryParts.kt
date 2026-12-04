package ph.fslquest.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What every ui gallery entry shares (UB-17). Not an entry itself: GalleryListTest counts only *Gallery.kt files.

/**
 * An entry's words by their key's name (`t("btn.start")`, `t("s57.res", "n" to 7)`): :ui cannot see :data's typed keys,
 * so the app's gallery hands each entry this lookup (Entries.kt). A key that does not exist fails the gallery checks.
 */
fun interface Lines {
    operator fun invoke(key: String, vararg slots: Pair<String, Any>): String
}

/** One state of a piece, with its name under it (a gallery label, typed in English, as on the website). */
@Composable
fun Cell(name: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(bottom = Tokens.space4), Arrangement.spacedBy(Tokens.space2)) {
        content()
        BasicText(name, style = LocalType.current.body.copy(fontSize = Tokens.textSm, color = Tokens.cText2))
    }
}

/** A group of states, such as one kind of button. */
@Composable
fun Head(name: String) {
    BasicText(name, Modifier.padding(vertical = Tokens.space2).semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.textLg))
}

/** The states of an entry, one under the other. */
@Composable
fun States(content: @Composable ColumnScope.() -> Unit) = Column(content = content)
