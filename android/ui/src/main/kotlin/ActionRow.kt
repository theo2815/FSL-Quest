package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens

/**
 * The buttons at the end of a screen or a card: stacked full width on a phone, side by side when there is room. The
 * first button is the main way forward, so it is first in reading order. Each button starts from 14 times the text size
 * and shares what is left of its row; past 24 times it stops, since a full-width button on a wide screen reads as a
 * banner. A row that does not fit wraps, so nothing scrolls sideways (NFR-37).
 *
 * @param fit each button starts from the width of its own words, so a long label stays on one line beside a short one.
 * @param sticky the bar look: a top line on the page colour, above the navigation bar.
 *   shortcut: the bar does not pin itself; the screen frames (UB-18) put it below their scrolling part.
 */
@Composable
fun ActionRow(modifier: Modifier = Modifier, sticky: Boolean = false, fit: Boolean = false, content: @Composable () -> Unit) {
    val scale = LocalDensity.current.fontScale
    val space = if (LocalTightBar.current) Tokens.space2 else Tokens.space3
    val bar = if (!sticky) Modifier else Modifier
        .background(Tokens.cBg)
        // A 1 dp line inside the bar, over its background. It was drawn under the background and centred on the top
        // edge, so only its upper half showed, painted over the last line of words above the bar (UB-33).
        .drawBehind { val y = 0.5.dp.toPx(); drawLine(Tokens.cLockedEdge, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
        .padding(vertical = space)
    Layout(content, modifier.fillMaxWidth().then(bar)) { measurables, constraints ->
        val gap = space.roundToPx()
        val width = constraints.maxWidth
        val cap = (24 * Tokens.textMd.value * scale).dp.roundToPx()
        val basis = measurables.map {
            (if (fit) it.maxIntrinsicWidth(Constraints.Infinity) else (14 * Tokens.textMd.value * scale).dp.roundToPx()).coerceAtMost(width)
        }
        val rows = mutableListOf<MutableList<Int>>()
        var used = 0
        basis.forEachIndexed { i, b ->
            if (rows.isEmpty() || used + gap + b > width) { rows += mutableListOf(i); used = b } else { rows.last() += i; used += gap + b }
        }
        val placed = arrayOfNulls<Placeable>(measurables.size)
        for (row in rows) {
            val share = (width - row.sumOf { basis[it] } - gap * (row.size - 1)) / row.size
            for (i in row) placed[i] = measurables[i].measure(Constraints.fixedWidth(minOf(basis[i] + share, cap, width)))
        }
        val heights = rows.map { row -> row.maxOf { placed[it]!!.height } }
        layout(width, heights.sum() + gap * (rows.size - 1).coerceAtLeast(0)) {
            var y = 0
            rows.forEachIndexed { r, row ->
                var x = 0
                for (i in row) { placed[i]!!.placeRelative(x, y); x += placed[i]!!.width + gap }
                y += heights[r] + gap
            }
        }
    }
}
