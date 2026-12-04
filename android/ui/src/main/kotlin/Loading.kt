package ph.fslquest.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Something is on its way: a turning circle with words (still under reduced motion), or tan blocks where the content
 * will be, with the same words. The words are never left out: a wait reads without the motion.
 * @param blocks how many tan lines stand in for the content.
 * @param color the circle and words on a box that sets its own colours (a loading SignerBox, the camera getting ready).
 */
@Composable
fun Loading(text: String, modifier: Modifier = Modifier, blocks: Int = 0, color: Color = Tokens.cText2) {
    Column(modifier, Arrangement.spacedBy(Tokens.space2)) {
        // The tan edge: the page's second colour was too pale to see on the page (AF-22).
        repeat(blocks) { i ->
            Box(Modifier.fillMaxWidth(0.9f - (i % 3) * 0.2f).height(em(Tokens.textMd, 1f)).background(Tokens.cLockedEdge, RoundedCornerShape(Tokens.radiusSm)))
        }
        Row(
            Modifier.testTag("status=loading").semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(Tokens.space2),
        ) {
            Spinner(color, em(Tokens.textMd), Modifier.padding(top = 2.dp))
            BasicText(text, style = LocalType.current.body.copy(color = color, fontWeight = Tokens.weightStrong))
        }
    }
}

/** The turning circle of Loading and of a loading Button; it stands still under reduced motion (NFR-27). */
@Composable
internal fun Spinner(color: Color, size: Dp, modifier: Modifier = Modifier) {
    // The flag is read once by the theme, so this branch never flips while shown.
    val turn = if (LocalMotion.current.reduced) 0f
    else rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(1200, easing = LinearEasing))).value
    Icon(R.drawable.ic_circle_dashed, modifier.size(size).graphicsLayer { rotationZ = turn }, color)
}
