package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A section card with an icon title and an optional hint, such as a group of Settings or a group of choices. TalkBack
 * reads the title (a heading) and then what the group holds, together.
 */
@Composable
fun Group(title: String, @DrawableRes icon: Int, modifier: Modifier = Modifier, hint: String? = null, content: @Composable ColumnScope.() -> Unit = {}) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    Column(
        modifier.fillMaxWidth().semantics { isTraversalGroup = true }
            .background(Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape).padding(Tokens.space4),
        Arrangement.spacedBy(Tokens.space3),
    ) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(Tokens.space2), Alignment.CenterVertically) {
            Icon(icon, Modifier.size(em(Tokens.textXl, 1f)))
            BasicText(title, style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
        }
        content()
        if (hint != null) BasicText(hint, style = LocalType.current.body.copy(color = Tokens.cText2))
    }
}
