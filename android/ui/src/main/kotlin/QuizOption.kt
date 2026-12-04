package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** After the answer every option is off; the right one, the miss and the right answer keep their marks. */
enum class OptionState(val mark: String?, @DrawableRes val icon: Int?) {
    REST(null, null),
    RIGHT("right", R.drawable.ic_circle_check),
    MISS("miss", R.drawable.ic_x), // warm, never alarm red (FR-52)
    ANSWER("answer", R.drawable.ic_check), // shown at once after a miss
    OFF(null, null),
}

/** One or two characters are the answer itself (a letter such as A, Ñ or NG, or a number): centred and big (audit L569). */
internal fun soloAnswer(label: String) = label.codePointCount(0, label.length) in 1..2

/**
 * A quiz option of Watch & Pick and Match (design-system.md § Part B; FR-28, FR-29), the twin of
 * web/src/lib/ui/QuizOption.svelte. Its mark is an icon beside the words, so it reads in grey (NFR-26).
 *
 * @param label the option's words; left out when [content] holds a small SignerBox (a Match sign).
 * @param letter a letter in front: A, B, C, D.
 * @param mark the words of the mark: "Right", "Not this one", "The answer"; "Chosen" with [chosen], "Not a pair" in Match.
 * @param chosen Match: the first tap of a pair, waiting for the second (stays down, shows a check).
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 */
@Composable
fun QuizOption(
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    letter: String? = null,
    state: OptionState = OptionState.REST,
    mark: String? = null,
    chosen: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    content: (@Composable () -> Unit)? = null,
) = Option(onPick, modifier, label, letter, state, mark, chosen, interactionSource, content, markLines = 1, compact = false)

/** [markLines]: the lines kept free for the mark, so a row never grows after an answer. [compact]: a Match cell. */
@Composable
internal fun Option(
    onPick: () -> Unit,
    modifier: Modifier,
    label: String?,
    letter: String?,
    state: OptionState,
    mark: String?,
    chosen: Boolean,
    interactionSource: MutableInteractionSource?,
    content: (@Composable () -> Unit)?,
    markLines: Int,
    compact: Boolean,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val motion = LocalMotion.current
    val open = state == OptionState.REST
    val solo = content == null && letter == null && label != null && soloAnswer(label)

    var border = Tokens.cLockedEdge
    var fill = Tokens.cSurface
    var ink = Tokens.cText
    var dashed = false
    when {
        state == OptionState.RIGHT -> { border = Tokens.cRight; fill = Tokens.cRightFill }
        // A miss has a dashed edge and right a solid one: in grey their fills match, so the edge tells them apart (NFR-26).
        state == OptionState.MISS -> { border = Tokens.cMiss; fill = Tokens.cMissFill; dashed = true }
        state == OptionState.ANSWER -> border = Tokens.cRight
        state == OptionState.OFF -> { fill = Tokens.cLocked; ink = Tokens.cOnLocked; dashed = true }
        chosen -> { border = Tokens.cPrimary; fill = Tokens.cBg2 }
        hovered && !pressed -> border = Tokens.cText2
    }
    val depth = when {
        !open -> 0.dp
        chosen || pressed -> Tokens.pressDepthDown
        hovered -> Tokens.pressDepth + 2.dp
        else -> Tokens.pressDepth
    }
    val edge by animateDpAsState(depth, tween(motion.durFast, easing = Tokens.easeOut))
    val face by animateColorAsState(fill, tween(motion.durFade))
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val control = if (open) Modifier.semantics { if (chosen) selected = true }.clickable(source, null, role = Role.Button, onClick = onPick)
    else Modifier.semantics(mergeDescendants = true) { disabled() }

    Box(modifier.padding(bottom = Tokens.pressDepth), propagateMinConstraints = true) {
        Column(
            Modifier
                .then(if (state.mark != null) Modifier.testTag("status=${state.mark}") else Modifier)
                .offset(y = if (open) Tokens.pressDepth - edge else 0.dp) // off: flat, no lift or press
                .focusRing(focused, Tokens.radiusMd)
                .edgeBelow(Tokens.cLockedEdge, edge, Tokens.radiusMd)
                .background(face, shape)
                .then(if (dashed) Modifier.dashedBorder(3.dp, border, Tokens.radiusMd) else Modifier.border(3.dp, border, shape))
                .then(control)
                .fillMaxWidth()
                .heightIn(min = Tokens.tapMin)
                .padding(if (compact) Tokens.space2 else Tokens.space3)
                .padding(horizontal = if (compact) 0.dp else Tokens.space1),
            Arrangement.spacedBy(Tokens.space1, Alignment.CenterVertically),
        ) {
            val type = LocalType.current
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space3), verticalAlignment = Alignment.CenterVertically) {
                if (letter != null) {
                    // The tile keeps its own colour, so a chosen row still shows its letter tile. 2rem on the website,
                    // so it grows with the text size.
                    Box(
                        Modifier.size(em(Tokens.textMd, 2f)).background(if (chosen) Tokens.cSurface else Tokens.cBg2, RoundedCornerShape(Tokens.radiusSm)),
                        Alignment.Center,
                    ) { BasicText(letter, style = type.display.copy(fontSize = Tokens.textLg, color = ink, lineHeight = 1.em)) }
                }
                when {
                    content != null -> Box(Modifier.weight(1f), Alignment.Center) { content() }
                    solo -> BasicText(label, Modifier.weight(1f), style = type.display.copy(fontSize = Tokens.text2xl, color = ink, textAlign = TextAlign.Center))
                    else -> BasicText(label.orEmpty(), Modifier.weight(1f), style = type.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, color = ink))
                }
            }
            // The mark's line is always there, empty until a mark comes, so a row never grows after an answer.
            val markStyle = type.body.copy(
                fontSize = Tokens.textMd, fontWeight = Tokens.weightStrong,
                color = if (state == OptionState.ANSWER) Tokens.cRight else ink,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = em(Tokens.textMd, 1.25f * markLines)),
                Arrangement.spacedBy(Tokens.space1, if (solo || compact) Alignment.CenterHorizontally else Alignment.End),
                Alignment.Top,
            ) {
                if (mark != null) {
                    // The icon stays beside the first line, and a mark that wraps ("Hindi magkapareha") keeps its lines
                    // under each other, so the icon is never left alone beside centred lines.
                    val icon = state.icon ?: if (chosen) R.drawable.ic_check else null
                    if (icon != null) Icon(icon, Modifier.padding(top = 2.dp).size(em(Tokens.textMd)), markStyle.color)
                    BasicText(mark, Modifier.weight(1f, fill = false), style = markStyle.copy(textAlign = if (solo || compact) TextAlign.Start else TextAlign.End))
                }
            }
        }
    }
}
