package ph.fslquest.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens
import kotlin.math.roundToInt

// Small drawing helpers the ui pieces share. Not pieces: a feature never draws.

/** A size that follows its line's text, as the website's `em`: an icon 1.25 times its words grows with the phone's text size. */
@Composable
internal fun em(size: TextUnit, times: Float = 1.25f): Dp = with(LocalDensity.current) { (size * times).toDp() }

/** The solid edge under a piece (a button's press edge, a card's edge): its own shape, [depth] lower, drawn behind it. */
internal fun Modifier.edgeBelow(color: Color, depth: Dp, corner: Dp) = drawBehind {
    if (depth > 0.dp) drawRoundRect(color, Offset(0f, depth.toPx()), size, CornerRadius(minOf(corner.toPx(), size.minDimension / 2)))
}

/** A dashed edge inside the piece (off, waiting, empty, not yet), drawn over what the piece holds, as `border` is. */
internal fun Modifier.dashedBorder(width: Dp, color: Color, corner: Dp) = drawWithContent {
    drawContent()
    val w = width.toPx()
    val r = minOf(corner.toPx(), size.minDimension / 2) - w / 2
    drawRoundRect(
        color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * w, 2 * w))),
    )
}

/**
 * At least [ratio] of its width tall (the website's `aspect-ratio: 4 / 3`), and taller when its words need it, so large
 * text is never cut (NFR-25). It answers intrinsic sizes too, so a row can line its cells up (MatchBoard).
 */
internal fun Modifier.minAspect(ratio: Float): Modifier = this then MinAspect(ratio)

private class MinAspect(val ratio: Float) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val min = if (constraints.hasBoundedWidth) (constraints.maxWidth * ratio).roundToInt() else 0
        val placeable = measurable.measure(constraints.copy(minHeight = maxOf(constraints.minHeight, min).coerceAtMost(constraints.maxHeight)))
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        maxOf(measurable.minIntrinsicHeight(width), (width * ratio).roundToInt())

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        maxOf(measurable.maxIntrinsicHeight(width), (width * ratio).roundToInt())
}

/** The focus ring (a keyboard on a tablet or a Chromebook): the focus colour, a gap outside the piece. */
internal fun Modifier.focusRing(focused: Boolean, corner: Dp) = drawBehind {
    if (!focused) return@drawBehind
    val ring = Tokens.focusRing.toPx()
    val out = Tokens.focusGap.toPx() + ring / 2
    drawRoundRect(
        Tokens.cFocus, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out),
        CornerRadius(corner.toPx() + out), style = Stroke(ring),
    )
}
