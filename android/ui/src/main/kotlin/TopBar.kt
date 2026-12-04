package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Back (an arrow) or close (a cross), with its name for TalkBack. */
class Exit(val close: Boolean, val label: String, val onClick: () -> Unit = {})

/** The exam's time-left bar under the countdown chip: [label] is its name. */
class TimeLeft(val value: Int, val max: Int, val label: String)

/**
 * The bar at the top of every screen, the twin of web/src/lib/ui/TopBar.svelte: back or close, the title, up to 2
 * status chips (FR-125, FR-126), and under them the lesson parts (StepParts, in [content]) or the exam countdown, always
 * in view (FR-98). Long titles break; nothing is cut off. It pads for the status bar.
 */
@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    exit: Exit? = null,
    chips: List<Pair<ChipStatus, String>> = emptyList(),
    time: TimeLeft? = null,
    content: (@Composable () -> Unit)? = null,
) {
    // A bigger title from a tablet up; on a phone the smaller one leaves room for the chips (AF-15).
    val size = if (LocalFrameWidth.current == FrameWidth.PHONE) Tokens.textLg else Tokens.textXl
    // The chips' words in StatusChip's text style (the countdown's bigger one always has its own row): each chip's
    // line and the widest word. Measured as Android lays words out: it keeps "Naka-save" whole, where a min intrinsic
    // width breaks at the hyphen.
    val measurer = rememberTextMeasurer()
    val chipStyle = LocalType.current.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong)
    val shown = chips.take(2).map { it.second }
    val chipText = shown.sumOf { measurer.measure(it, chipStyle).size.width }
    val chipWord = shown.flatMap { it.split(' ') }.maxOfOrNull { measurer.measure(it, chipStyle).size.width } ?: 0
    Column(
        modifier.fillMaxWidth().background(Tokens.cBg2)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = Tokens.space4, vertical = Tokens.space2),
        Arrangement.spacedBy(Tokens.space2),
    ) {
        Line(
            exit = { if (exit != null) Button(exit.label, exit.onClick, kind = ButtonKind.QUIET, icon = if (exit.close) R.drawable.ic_x else R.drawable.ic_arrow_left, iconOnly = true) },
            title = { BasicText(title, Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = size, lineBreak = LineBreak.Heading)) },
            chips = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                    for ((status, words) in chips.take(2)) StatusChip(status, words)
                }
            },
            // In a timed exam the chips get their own row, so the bar keeps one layout as the time runs down.
            ownRow = time != null,
            chipCount = shown.size,
            chipText = chipText,
            chipWord = chipWord,
        )
        if (time != null) Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.CenterVertically) {
            // The clock in front tells the time bar from a progress bar that fills (SCR-56a).
            Icon(R.drawable.ic_timer, Modifier.size(Tokens.space5))
            ProgressBar(time.value, time.max, time.label, Modifier.weight(1f), time = true)
        }
        if (content != null) content()
    }
}

/**
 * Back or close, the title and the chips share one row (AF-26): the title gets what the chips leave, but never less
 * than 9 times the text size; the chips wrap their own words first, never inside a word. Only when even that does not
 * fit (a long title, a long word, a 320 dp phone, big text) do the chips go to their own row, from the start, so nothing
 * scrolls sideways.
 */
@Composable
private fun Line(exit: @Composable () -> Unit, title: @Composable () -> Unit, chips: @Composable () -> Unit, ownRow: Boolean, chipCount: Int, chipText: Int, chipWord: Int) {
    val hasChips = chipCount > 0
    val titleMin = em(Tokens.textMd, 9f)
    val chipsMin = em(Tokens.textMd, 7f)
    Layout(listOf(exit, title, chips)) { (exits, titles, chipRows), constraints ->
        val width = constraints.maxWidth
        val gap = Tokens.space3.roundToPx()
        val back = exits.firstOrNull()?.measure(Constraints(maxWidth = width))
        val start = back?.let { it.width + gap } ?: 0
        val room = width - start
        val chipWant = if (hasChips) chipRows.first().maxIntrinsicWidth(Constraints.Infinity) else 0
        // The widest word on one line, with a chip's edge, icon and padding (what the row wants beyond its words): beside
        // the title the chips never get less, so no word is split in two.
        val chipNeed = if (hasChips) (chipWant - chipText - Tokens.space2.roundToPx() * (chipCount - 1)) / chipCount + chipWord else 0
        val chipWidth = minOf(chipWant, maxOf(room - gap - titleMin.roundToPx(), chipsMin.roundToPx(), chipNeed))
        val oneRow = !hasChips || (!ownRow && room - gap - chipWidth >= titleMin.roundToPx())
        // The chips first, with all the room the title leaves: measured at exactly their intrinsic width, words can wrap.
        val chip = if (hasChips) chipRows.first().measure(Constraints(maxWidth = if (oneRow) room - gap - titleMin.roundToPx() else width)) else null
        val name = titles.first().measure(Constraints(maxWidth = if (oneRow && chip != null) room - gap - chip.width else room))
        val lineHeight = maxOf(back?.height ?: 0, name.height, if (oneRow) chip?.height ?: 0 else 0)
        val height = lineHeight + if (!oneRow && chip != null) Tokens.space2.roundToPx() + chip.height else 0
        layout(width, height) {
            back?.placeRelative(0, (lineHeight - back.height) / 2)
            name.placeRelative(start, (lineHeight - name.height) / 2)
            if (chip != null) {
                if (oneRow) chip.placeRelative(width - chip.width, (lineHeight - chip.height) / 2)
                else chip.placeRelative(0, lineHeight + Tokens.space2.roundToPx())
            }
        }
    }
}
