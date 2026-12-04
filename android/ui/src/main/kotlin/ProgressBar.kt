package ph.fslquest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * How far along: the words first ("Sign 2 of 5", "40% finished"), the bar only repeats them. Course progress may show a
 * percent (FR-65); a Sign Check never does (FR-52).
 * @param time the time-left bar of a timed exam: it sits under the countdown chip (FR-98), so [text] is only its name.
 */
@Composable
fun ProgressBar(value: Int, max: Int, text: String, modifier: Modifier = Modifier, time: Boolean = false) {
    // A short count ("Sign 2 of 5") gets one segment per step; a percent (max 100) stays one smooth bar.
    val steps = if (!time && max in 2..20) max else 0
    val range = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat())
    if (time) return Bar(value, max, 0, modifier.fillMaxWidth().semantics { contentDescription = text; progressBarRangeInfo = range })
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { progressBarRangeInfo = range }, Arrangement.spacedBy(Tokens.space1)) {
        BasicText(text, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
        Bar(value, max, steps, Modifier.fillMaxWidth())
    }
}

/** The 12 dp bar: the empty part tan with an edge, so it shows on sand; segments are cut apart, so the page shows between. */
@Composable
private fun Bar(value: Int, max: Int, steps: Int, modifier: Modifier) {
    Canvas(modifier.height(12.dp)) {
        val r = CornerRadius(size.height / 2)
        val line = 1.dp.toPx()
        if (steps == 0) {
            drawRoundRect(Tokens.cLocked, cornerRadius = r)
            drawRoundRect(Tokens.cLockedEdge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), r, Stroke(line))
            val done = size.width * value.coerceIn(0, max) / max.coerceAtLeast(1)
            if (done > 0) drawRoundRect(Tokens.cPrimary, size = Size(done.coerceAtLeast(size.height), size.height), cornerRadius = r)
        } else {
            val gap = 3.dp.toPx()
            val each = (size.width + gap) / steps - gap
            for (i in 0 until steps) {
                val at = Offset(i * (each + gap), 0f)
                // Only the two ends keep the bar's round shape.
                val round = if (i == 0 || i == steps - 1) r else CornerRadius.Zero
                if (i < value) drawRoundRect(Tokens.cPrimary, at, Size(each, size.height), round)
                else {
                    drawRoundRect(Tokens.cLocked, at, Size(each, size.height), round)
                    drawRoundRect(Tokens.cLockedEdge, at + Offset(line / 2, line / 2), Size(each - line, size.height - line), round, Stroke(line))
                }
            }
        }
    }
}
