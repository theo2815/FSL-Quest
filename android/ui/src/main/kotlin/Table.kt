package ph.fslquest.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** A count bar in a cell: its words ("3 of 5 students done") above it, never a percent (FR-108). */
data class TableBar(val value: Int, val max: Int, val text: String)

/**
 * A cell: plain words ([text]; "" is an empty cell), or marks (each an icon and words), a count bar and row buttons
 * under them. A score mark ("8 of 10 right") takes the trophy icon, never the star, which means lesson stars and
 * Mastered. [beside]: in the card form a cell of one row button sits beside the row's name (SCR-75's Remove).
 */
class TableCell(
    val text: String? = null,
    val marks: List<Mark> = emptyList(),
    val bar: TableBar? = null,
    val actions: List<RowAction> = emptyList(),
    val beside: Boolean = false,
) {
    /** A cell of only buttons needs no column name in the card: the buttons say what they do. */
    internal val named get() = !text.isNullOrEmpty() || marks.isNotEmpty() || bar != null
    internal val empty get() = !named && actions.isEmpty()
}

class TableRow(val head: String, val cells: List<TableCell>)

/**
 * A table of students or results, the twin of web/src/lib/ui/Table.svelte. From 600 dp of its own width (in the text's
 * size, as the frames) it is a real table; under that each row is one card, and every value shows its column's name on
 * the same line, so nothing scrolls sideways (NFR-37). It follows its own width, so it is right in any frame.
 *
 * @param caption what the table holds, such as "5 students".
 * @param columns the column names; the first names the row heads (such as "Name").
 */
@Composable
fun Table(caption: String, columns: List<String>, rows: List<TableRow>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = frameWidth(maxWidth, LocalDensity.current.fontScale) != FrameWidth.PHONE
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2)) {
            BasicText(caption, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2))
            if (wide) Grid(columns, rows) else Cards(columns, rows)
        }
    }
}

@Composable
private fun Grid(columns: List<String>, rows: List<TableRow>) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val strong = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)
    val line = @Composable { Box(Modifier.fillMaxWidth().height(2.dp).background(Tokens.cLockedEdge)) }
    // TalkBack hears each value with its row and column, as in a real table.
    val cell = @Composable { r: Int, c: Int, content: @Composable () -> Unit, m: Modifier ->
        Box(m.semantics(mergeDescendants = true) { collectionItemInfo = CollectionItemInfo(r, 1, c, 1) }.padding(horizontal = Tokens.space4, vertical = Tokens.space2)) { content() }
    }
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Tokens.cSurface).border(2.dp, Tokens.cLockedEdge, shape)
            .semantics { collectionInfo = CollectionInfo(rows.size + 1, columns.size) },
    ) {
        Row(Modifier.fillMaxWidth().background(Tokens.cBg2)) {
            columns.forEachIndexed { c, name -> cell(0, c, { BasicText(name, style = strong) }, Modifier.weight(1f)) }
        }
        rows.forEachIndexed { r, row ->
            line()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                cell(r + 1, 0, { BasicText(row.head, style = strong) }, Modifier.weight(1f))
                row.cells.forEachIndexed { c, value -> cell(r + 1, c + 1, { Value(value) }, Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cards(columns: List<String>, rows: List<TableRow>) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val type = LocalType.current
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space3)) {
        for (row in rows) {
            val beside = row.cells.firstOrNull { it.beside }
            Column(
                Modifier.fillMaxWidth().background(Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape)
                    .padding(horizontal = Tokens.space4, vertical = Tokens.space3),
                Arrangement.spacedBy(Tokens.space2),
            ) {
                // The name and its one row button share the card's first line, the name level with the button.
                // The name and its one row button share the card's first line, the name level with the button, while the
                // name's longest word fits beside it; else the button goes under the name (320 dp at 200% text).
                Layout({
                    Box(Modifier.heightIn(min = if (beside != null) Tokens.tapMin else 0.dp), Alignment.CenterStart) {
                        BasicText(row.head, Modifier.semantics { heading() }, style = type.display.copy(fontSize = Tokens.textLg, lineHeight = Tokens.leadingTight.em))
                    }
                    if (beside != null) RowButtons(beside.actions)
                }, Modifier.fillMaxWidth()) { parts, c ->
                    val gap = Tokens.space3.roundToPx()
                    val button = parts.getOrNull(1)?.measure(Constraints(maxWidth = c.maxWidth))
                    val room = c.maxWidth - (button?.let { it.width + gap } ?: 0)
                    val side = button == null || parts[0].minIntrinsicWidth(Constraints.Infinity) <= room
                    val name = parts[0].measure(Constraints(maxWidth = if (side) room else c.maxWidth))
                    val height = if (side) maxOf(name.height, button?.height ?: 0) else name.height + gap + button!!.height
                    layout(c.maxWidth, height) {
                        name.placeRelative(0, 0)
                        button?.placeRelative(if (side) c.maxWidth - button.width else 0, if (side) 0 else name.height + gap)
                    }
                }
                row.cells.forEachIndexed { c, value ->
                    if (value === beside || value.empty) return@forEachIndexed
                    // "Joined Nov 20": the name and its value share a line, and wrap only when they must.
                    FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2), Arrangement.spacedBy(Tokens.space1)) {
                        if (value.named) BasicText(columns[c + 1], style = type.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2))
                        Value(value)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Value(cell: TableCell) {
    if (cell.text != null) return BasicText(cell.text, style = LocalType.current.body)
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
        if (cell.marks.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space3), verticalArrangement = Arrangement.spacedBy(Tokens.space1)) {
            for (mark in cell.marks) InlineStatus(mark)
        }
        cell.bar?.let { ProgressBar(it.value, it.max, it.text) }
        if (cell.actions.isNotEmpty()) RowButtons(cell.actions)
    }
}
