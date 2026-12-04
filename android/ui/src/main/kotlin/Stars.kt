package ph.fslquest.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stars for a lesson, 0 to 3 of 3 (FR-57), always with the words ("2 of 3 stars"): the icons are decoration.
 * [big]: the lesson summary's stars, 48 dp but never wider than a fifth of the width; they pop in once, one after
 * another, never looping, and stand still under reduced motion.
 */
@Composable
fun Stars(count: Int, text: String, modifier: Modifier = Modifier, small: Boolean = false, big: Boolean = false) {
    BoxWithConstraints(modifier) {
        val size = when {
            big -> minOf(Tokens.space7, maxWidth / 5)
            small -> Tokens.space5
            else -> Tokens.space6
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), itemVerticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(Tokens.space1)) {
                for (n in 1..3) Star(on = n <= count, size, pop = if (big && n <= count) n - 1 else null)
            }
            val style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)
            BasicText(text, style = if (big) style.copy(fontSize = Tokens.textLg) else style)
        }
    }
}

@Composable
private fun Star(on: Boolean, size: Dp, pop: Int?) {
    val motion = LocalMotion.current
    val scale = remember { Animatable(if (pop == null || motion.reduced) 1f else 0.4f) }
    if (pop != null) LaunchedEffect(Unit) {
        delay(150L * pop)
        scale.animateTo(1f, tween(motion.durSlow, easing = Tokens.easeBounce))
    }
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale.value; scaleY = scale.value; alpha = scale.value.coerceAtMost(1f) }
            // An earned star is filled with the sun colour under its ink outline.
            .drawBehind { if (on) drawPath(star(this.size.width), Tokens.cAction) },
    ) {
        Icon(R.drawable.ic_star, Modifier.size(size), if (on) Tokens.cText else Tokens.cText2)
    }
}

/** A five-point star a little inside the icon's outline (the packed star is drawn on a 24-unit box, centred near 12, 12.5). */
private fun star(width: Float) = Path().apply {
    val u = width / 24
    for (i in 0 until 10) {
        val r = (if (i % 2 == 0) 9.2f else 3.9f) * u
        val a = -PI / 2 + i * PI / 5
        val x = 12 * u + r * cos(a).toFloat()
        val y = 12.6f * u + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
