package ph.fslquest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The hold ring, the twin of web/src/lib/ui/HoldRing.svelte: the time left in the signing window, in seconds (FR-44).
 * Never a percent, a score or an accuracy (FR-52): the ring is only drawn, and the words say the seconds.
 *
 * @param used the share of the window used, 0 to 1. It only draws the ring; it is never shown as a number.
 * @param text the time left in words: "2 s left".
 * @param color the words' colour on what holds the ring (on the camera view, the camera's own ink).
 */
@Composable
fun HoldRing(used: Float, text: String, modifier: Modifier = Modifier, color: Color = Tokens.cText) {
    Row(modifier, Arrangement.spacedBy(Tokens.space2), Alignment.CenterVertically) {
        // The sun part is the time left: it shrinks clockwise as the seconds count down (AF-22).
        Canvas(Modifier.size(72.dp)) {
            val width = size.minDimension * 0.17f
            val inset = width / 2
            val box = Size(size.width - width, size.height - width)
            val sweep = used.coerceIn(0f, 1f) * 360f
            drawArc(Tokens.cAction, -90f + sweep, 360f - sweep, false, Offset(inset, inset), box, style = Stroke(width))
            drawArc(Tokens.cText, -90f, sweep, false, Offset(inset, inset), box, style = Stroke(width))
        }
        BasicText(text, Modifier.weight(1f, fill = false), style = LocalType.current.display.copy(fontSize = Tokens.textMd, color = color, fontFeatureSettings = "tnum"))
    }
}
