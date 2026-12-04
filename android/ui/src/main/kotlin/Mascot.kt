package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalCharacterShown
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The character's slot: Bao's pose and, beside it, a line of 12 words or fewer in a speech bubble (design-system.md
 * § Components). Until CH-11C wires the art, the pose is a labelled box. The words around it always carry the
 * instruction, so the whole slot is hidden from TalkBack, and every screen works with it hidden (NFR-23): it draws
 * nothing when [LocalCharacterShown] is false (the gallery's character switch).
 *
 * @param pose a still pose of the character catalog, such as standing, rest, look, hooray.
 * @param small 48 dp instead of 96 dp.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, pose: String = "standing", line: String? = null, small: Boolean = false) {
    if (!LocalCharacterShown.current) return
    val body = if (small) Tokens.space7 else 96.dp
    BoxWithConstraints(modifier.clearAndSetSemantics { testTag = "mascot" }) {
        // The bubble sits beside Bao while it gets 8 times the text size; below that it wraps under him.
        val beside = maxWidth >= body + Tokens.space2 + Tokens.textMd.value.dp * 8f * LocalDensity.current.fontScale
        // The label grows with the text size, so it is never cut (NFR-25); the art that replaces it keeps its size.
        val bao = @Composable {
            Box(
                Modifier.sizeIn(minWidth = body, minHeight = body).background(Tokens.cBg2, RoundedCornerShape(Tokens.radiusMd)).dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusMd),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(pose, Modifier.padding(Tokens.space1), style = LocalType.current.body.copy(fontSize = Tokens.textSm, color = Tokens.cText2, textAlign = TextAlign.Center))
            }
        }
        if (line == null) bao()
        else if (beside) Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.Bottom) {
            bao()
            Bubble(line, up = false, at = body / 2, Modifier.weight(1f, fill = false))
        } else Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            bao()
            Bubble(line, up = true, at = body / 2)
        }
    }
}

/** The speech bubble; its tail points at Bao: from its side when beside him, from its top once wrapped under him. */
@Composable
private fun Bubble(line: String, up: Boolean, at: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    BasicText(
        line,
        modifier
            .widthIn(max = 256.dp)
            .drawWithContent {
                drawContent()
                val half = 6.dp.toPx()
                val reach = 7.dp.toPx()
                val c = if (up) at.toPx().coerceIn(Tokens.space3.toPx() + half, size.width - Tokens.space3.toPx() - half) else size.height / 2
                val tail = Path().apply {
                    if (up) { moveTo(c - half, 0f); lineTo(c, -reach); lineTo(c + half, 0f) }
                    else { moveTo(0f, c - half); lineTo(-reach, c); lineTo(0f, c + half) }
                }
                drawPath(tail, Tokens.cSurface)
                drawPath(tail, Tokens.cText, style = Stroke(2.dp.toPx()))
                // Cover the bubble's own edge where the tail joins it.
                if (up) drawLine(Tokens.cSurface, Offset(c - half + 2.dp.toPx(), 1.dp.toPx()), Offset(c + half - 2.dp.toPx(), 1.dp.toPx()), 2.dp.toPx())
                else drawLine(Tokens.cSurface, Offset(1.dp.toPx(), c - half + 2.dp.toPx()), Offset(1.dp.toPx(), c + half - 2.dp.toPx()), 2.dp.toPx())
            }
            .background(Tokens.cSurface, shape)
            .border(2.dp, Tokens.cText, shape)
            .padding(horizontal = Tokens.space3, vertical = Tokens.space2),
        style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong),
    )
}
