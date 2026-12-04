package ph.fslquest.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** A line with a bold start: a how-to line ("Hand shape:" ...), the common mistake, "Also signed as". */
data class HeadLine(val head: String, val text: String)

/** The meaning in another language, with the language's name. */
data class OtherMeaning(val lang: String, val text: String)

/**
 * The sign card of Learn (design-system.md § Part B), the twin of web/src/lib/ui/SignCard.svelte: the signer box with
 * half speed (FR-132), the meaning with one tap for the other two languages (FR-19), the three how-to lines and the
 * common mistake (FR-27), and "Also signed as" only where the FSL reviewer recorded a variant. The video sits above the
 * words on a phone and beside them when the card has room.
 *
 * @param signer the card's [SignerBox].
 * @param halfLabel the half-speed toggle's words; it is chosen while [half] is on. Left out for a photo.
 * @param moreLabel "2 more languages": the words of the tap that shows the other two.
 * @param open the meaning starts open (the gallery shows it so).
 * @param howto hand shape, where, movement.
 */
@Composable
fun SignCard(
    signer: @Composable () -> Unit,
    meaning: String,
    moreLabel: String,
    others: List<OtherMeaning>,
    howto: List<HeadLine>,
    modifier: Modifier = Modifier,
    halfLabel: String? = null,
    half: Boolean = false,
    onHalf: () -> Unit = {},
    pauseLabel: String? = null,
    onPause: () -> Unit = {},
    open: Boolean = false,
    mistake: HeadLine? = null,
    also: HeadLine? = null,
) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    BoxWithConstraints(
        modifier.fillMaxWidth().edgeBelow(Tokens.cLockedEdge, 2.dp, Tokens.radiusLg).background(Tokens.cSurface, shape)
            .border(2.dp, Tokens.cLockedEdge, shape).padding(Tokens.space4),
    ) {
        val video = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
                signer()
                if (halfLabel != null || pauseLabel != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                    if (halfLabel != null) Button(halfLabel, onHalf, kind = ButtonKind.SECOND, icon = R.drawable.ic_timer, chosen = half)
                    if (pauseLabel != null) Button(pauseLabel, onPause, kind = ButtonKind.SECOND, icon = R.drawable.ic_pause)
                }
            }
        }
        val words = @Composable { Words(meaning, moreLabel, others, open, howto, mistake, also) }
        // Side by side from 640 dp of card (40 times the text size, as the website's 40em): the video stops at 416 dp, so
        // the words beside it reach about as far down (audit L394); the words keep at least 320 dp.
        val gap = Tokens.space4
        val width = maxWidth
        if (width / LocalDensity.current.fontScale >= 640.dp) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Box(Modifier.width(minOf(416.dp, width - gap - 320.dp))) { video() }
            Box(Modifier.weight(1f)) { words() }
        } else Column(verticalArrangement = Arrangement.spacedBy(gap)) { video(); words() }
    }
}

@Composable
private fun Words(meaning: String, moreLabel: String, others: List<OtherMeaning>, open: Boolean, howto: List<HeadLine>, mistake: HeadLine?, also: HeadLine?) {
    val type = LocalType.current
    var shown by rememberSaveable { mutableStateOf(open) }
    val turn by animateFloatAsState(if (shown) 90f else 0f, tween(LocalMotion.current.durMove, easing = Tokens.easeOut))
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Column(verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
        Column(Modifier.fillMaxWidth().background(Tokens.cBg2, RoundedCornerShape(Tokens.radiusMd))) {
            // The meaning and its tap: TalkBack hears it as one button that is expanded or collapsed.
            FlowRow(
                Modifier.fillMaxWidth().focusRing(focused, Tokens.radiusMd)
                    .semantics(mergeDescendants = true) { if (shown) collapse { shown = false; true } else expand { shown = true; true } }
                    .clickable(source, null, role = Role.Button) { shown = !shown }
                    .heightIn(min = Tokens.tapMin).padding(horizontal = Tokens.space4, vertical = Tokens.space2),
                // The tap sits at the end of the meaning's line, or on a line of its own when the two do not fit.
                Arrangement.SpaceBetween, Arrangement.spacedBy(Tokens.space1),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(meaning, style = type.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
                Row(Modifier.padding(start = Tokens.space2), Arrangement.spacedBy(Tokens.space1), Alignment.CenterVertically) {
                    val more = type.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, color = Tokens.cLink)
                    Icon(R.drawable.ic_languages, Modifier.size(em(Tokens.textSm)), Tokens.cLink)
                    BasicText(moreLabel, style = more)
                    Icon(R.drawable.ic_chevron_right, Modifier.size(em(Tokens.textSm)).graphicsLayer { rotationZ = turn }, Tokens.cLink)
                }
            }
            if (shown) Column(Modifier.padding(start = Tokens.space4, end = Tokens.space4, bottom = Tokens.space3), Arrangement.spacedBy(Tokens.space1)) {
                for (other in others) BasicText(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Tokens.cText2, fontWeight = Tokens.weightStrong)) { append(other.lang) }
                        append("  ")
                        append(other.text)
                    },
                    style = type.body,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            howto.forEachIndexed { i, line ->
                Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2)) {
                    // The number disc is 1.75rem on the website, so it grows with the text size.
                    Box(Modifier.size(em(Tokens.textMd, 1.75f)).background(Tokens.cIsland1, CircleShape), Alignment.Center) {
                        BasicText("${i + 1}", style = type.body.copy(fontWeight = Tokens.weightStrong))
                    }
                    BasicText(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = Tokens.weightStrong)) { append(line.head) }
                            append(" ")
                            append(line.text)
                        },
                        Modifier.weight(1f).padding(top = 2.dp), style = type.body,
                    )
                }
            }
        }
        if (mistake != null) Note(mistake.text, kind = NoteKind.MISTAKE, head = mistake.head)
        if (also != null) Note(also.text, head = also.head)
    }
}
