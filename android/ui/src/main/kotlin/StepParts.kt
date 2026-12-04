package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The three parts of a lesson in order: Learn, Quick Quiz, Sign Check (FR-26), the twin of
 * web/src/lib/ui/StepParts.svelte. One row of 48 dp pills in every language: the part now shows its icon and word in a
 * bold ring; a done part is a filled pill with a check; a part to do is an outline with its icon. Only the part now
 * shows its word, so "Sign Check" never falls to a second row; every part keeps its word for TalkBack.
 *
 * @param label the list's name, such as "Lesson parts".
 * @param parts each part's word and icon.
 * @param now the index of the part now: the parts before it are done.
 * @param done the word TalkBack says after a done part, such as "Completed".
 */
@Composable
fun StepParts(label: String, parts: List<Pair<String, Int>>, now: Int, done: String, modifier: Modifier = Modifier) {
    // Wraps only at large text, where three pills pass 320 dp.
    FlowRow(
        modifier.semantics { isTraversalGroup = true; contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Tokens.space2),
        verticalArrangement = Arrangement.spacedBy(Tokens.space2),
    ) {
        parts.forEachIndexed { i, (word, icon) -> Part(word, icon, if (i < now) "done" else if (i == now) "now" else "to-do", done) }
    }
}

@Composable
private fun Part(word: String, @DrawableRes icon: Int, status: String, done: String) {
    val shape = RoundedCornerShape(Tokens.radiusPill)
    val look = when (status) {
        "now" -> Modifier.background(Tokens.cSurface, shape).border(3.dp, Tokens.cPrimary, shape)
        "done" -> Modifier.background(Tokens.cSurface, shape)
        else -> Modifier.border(2.dp, Tokens.cLockedEdge, shape)
    }
    val style = LocalType.current.body.copy(
        fontSize = Tokens.textSm,
        fontWeight = if (status == "now") Tokens.weightStrong else Tokens.weightBody,
        color = if (status == "to-do") Tokens.cText2 else Tokens.cText,
    )
    Row(
        Modifier
            .testTag("status=$status")
            .semantics(mergeDescendants = status == "now") {}
            .then(look)
            .heightIn(min = Tokens.tapMin)
            .widthIn(min = Tokens.tapMin)
            .padding(horizontal = Tokens.space3, vertical = Tokens.space1),
        Arrangement.spacedBy(Tokens.space1, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        // A done or to-do part says its word (and "Completed") to TalkBack from the icon's own box: on the whole pill the
        // accessibility check would take the tan edge for the colour of the hidden words.
        Box(if (status == "now") Modifier else Modifier.semantics(mergeDescendants = true) { text = AnnotatedString(if (status == "done") "$word ($done)" else word) }) {
            Icon(if (status == "done") R.drawable.ic_check else icon, Modifier.size(em(Tokens.textSm)), style.color)
        }
        if (status == "now") BasicText(word, Modifier.weight(1f, fill = false), style = style)
    }
}
