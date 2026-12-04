package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** One fact: an icon and a line, with an optional bold head (a label above its value). */
class Fact(@DrawableRes val icon: Int, val text: String, val head: String? = null)

/**
 * A short list of facts, each an icon and a line. [big]: larger words, for a result (points, stars). [tiles]: a row of
 * tiles with a large head, for a summary such as Progress' stars, points and badges (AF-32); the row stacks when the
 * words grow.
 */
@Composable
fun Facts(items: List<Fact>, modifier: Modifier = Modifier, big: Boolean = false, tiles: Boolean = false) {
    if (tiles) return Tiles(items, modifier)
    val style = LocalType.current.body.let { if (big) it.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong) else it }
    Column(modifier, Arrangement.spacedBy(Tokens.space3)) {
        for (fact in items) {
            Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2)) {
                Icon(fact.icon, Modifier.padding(top = 2.dp).size(em(style.fontSize)), Tokens.cPrimary)
                Column {
                    if (fact.head != null) BasicText(fact.head, style = style.copy(fontWeight = Tokens.weightStrong))
                    BasicText(fact.text, style = style)
                }
            }
        }
    }
}

/** One tile a row on a phone; three across once each gets 11 times the text size (so 200% text stacks them again). */
@Composable
private fun Tiles(items: List<Fact>, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val tile = Tokens.textMd.value.dp * 11f * LocalDensity.current.fontScale
        val across = ((maxWidth + Tokens.space3) / (tile + Tokens.space3)).toInt().coerceIn(1, items.size.coerceAtLeast(1))
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
            for (row in items.chunked(across)) {
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Tokens.space3)) {
                    for (fact in row) Tile(fact, Modifier.weight(1f).fillMaxHeight())
                    repeat(across - row.size) { Row(Modifier.weight(1f)) {} }
                }
            }
        }
    }
}

@Composable
private fun Tile(fact: Fact, modifier: Modifier) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    Row(
        modifier
            .semantics(mergeDescendants = true) {}
            .edgeBelow(Tokens.cLockedEdge, 2.dp, Tokens.radiusLg)
            .background(Tokens.cSurface, shape)
            .border(2.dp, Tokens.cLockedEdge, shape)
            .padding(horizontal = Tokens.space4, vertical = Tokens.space3),
        Arrangement.spacedBy(Tokens.space3),
        Alignment.CenterVertically,
    ) {
        Icon(fact.icon, Modifier.size(Tokens.space6), Tokens.cPrimary)
        Column {
            // The head (the number and its word) is large.
            if (fact.head != null) BasicText(fact.head, style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
            BasicText(fact.text, style = LocalType.current.body)
        }
    }
}
