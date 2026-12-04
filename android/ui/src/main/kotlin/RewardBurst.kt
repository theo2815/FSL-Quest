package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import kotlinx.coroutines.launch

/**
 * The reward burst (design-system.md § Part B; NFR-23), the twin of web/src/lib/ui/RewardBurst.svelte: it pops in once
 * and stops; under reduced motion it is the same still picture from the start. The words carry the meaning, never the
 * motion or a sound.
 *
 * @param word the big word: "Passed!".
 * @param line the line under it: "Your sign matched A."
 * @param still the still picture that reduced motion shows (the gallery shows it so).
 * @param heading the word is the screen's heading, when the burst stands in for the title.
 */
@Composable
fun RewardBurst(
    word: String,
    modifier: Modifier = Modifier,
    line: String? = null,
    @DrawableRes icon: Int = R.drawable.ic_sparkles,
    still: Boolean = false,
    heading: Boolean = false,
) {
    val motion = LocalMotion.current
    val start = if (still || motion.reduced) 1f else 0f
    val pop = remember { Animatable(start) }
    val rays = remember { Animatable(start) }
    // Once, never looping.
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, tween(motion.durSlow, easing = Tokens.easeBounce)) }
        rays.animateTo(1f, tween(1200, easing = Tokens.easeOut))
    }
    // About 3 to 1 on sand and on a white card (AF-19, L387).
    val ray = lerp(Tokens.cActionPress, Tokens.cText, 0.15f)
    BoxWithConstraints(
        modifier.fillMaxWidth().clipToBounds() // the rays never cover nearby text
            .drawBehind {
                // Decoration only: sun rays behind the card, solid out to most of the circle, so the still picture shows them too.
                val d = minOf(size.height, size.width, 320.dp.toPx())
                val r = d / 2
                val fade = Brush.radialGradient(0f to ray, 0.8f to ray, 1f to Color.Transparent, center = center, radius = r)
                val t = rays.value
                scale(0.7f + 0.3f * t) {
                    rotate(-40f * (1 - t)) {
                        for (i in 0 until 15) drawArc(
                            fade, i * 24f, 12f, true, Offset(center.x - r, center.y - r), Size(d, d), alpha = t.coerceIn(0f, 1f),
                        )
                    }
                }
            }
            .padding(horizontal = Tokens.space4, vertical = Tokens.space6),
        contentAlignment = Alignment.Center,
    ) {
        // The type shrinks with a narrow burst, so the longest single reward word stays whole at normal text sizes (AF-19,
        // L384). It never goes below a card title, so it still follows the text size (NFR-25).
        val density = LocalDensity.current
        val size = with(density) { (maxWidth.toPx() * 0.15f).coerceIn(Tokens.textXl.toPx(), Tokens.text3xl.toPx()).toSp() }
        val shape = RoundedCornerShape(Tokens.radiusLg)
        Column(
            Modifier.graphicsLayer {
                val s = 0.6f + 0.4f * pop.value
                scaleX = s; scaleY = s; alpha = pop.value.coerceIn(0f, 1f)
            }
                .padding(bottom = Tokens.pressDepth).edgeBelow(Tokens.cText, Tokens.pressDepth, Tokens.radiusLg)
                .background(Tokens.cSurface, shape).border(3.dp, Tokens.cText, shape)
                // The side padding gives way in a narrow card at big text (SCR-31 at 320 dp and 200%), so the face still fits.
                .padding(horizontal = minOf(Tokens.space5, maxWidth * 0.1f), vertical = Tokens.space4),
            Arrangement.spacedBy(Tokens.space1),
            Alignment.CenterHorizontally,
        ) {
            val type = LocalType.current
            Icon(icon, Modifier.size(40.dp))
            BasicText(
                word, if (heading) Modifier.semantics { heading() } else Modifier,
                style = type.display.copy(fontSize = size, lineHeight = Tokens.leadingTight.em, textAlign = TextAlign.Center),
            )
            if (line != null) BasicText(line, style = type.body.copy(fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center))
        }
    }
}
