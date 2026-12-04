package ph.fslquest.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

// Small drawing helpers the ui pieces share. Not pieces: a feature never draws.

/** A size that follows its line's text, as the website's `em`: an icon 1.25 times its words grows with the phone's text size. */
@Composable
internal fun em(size: TextUnit, times: Float = 1.25f): Dp = with(LocalDensity.current) { (size * times).toDp() }

/** The solid edge under a piece (a button's press edge, a card's edge): its own shape, [depth] lower, drawn behind it. */
internal fun Modifier.edgeBelow(color: Color, depth: Dp, corner: Dp) = drawBehind {
    if (depth > 0.dp) drawRoundRect(color, Offset(0f, depth.toPx()), size, CornerRadius(minOf(corner.toPx(), size.minDimension / 2)))
}

/** A dashed edge inside the piece (off, waiting, empty, not yet). Put it after the background, so it is drawn on top. */
internal fun Modifier.dashedBorder(width: Dp, color: Color, corner: Dp) = drawBehind {
    val w = width.toPx()
    val r = minOf(corner.toPx(), size.minDimension / 2) - w / 2
    drawRoundRect(
        color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * w, 2 * w))),
    )
}
