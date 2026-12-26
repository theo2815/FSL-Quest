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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * main (teal), go (the sun game button), second, quiet, warn (a step that cannot be undone: warm, never red), quiet warn
 * (a row button of a step that changes a student: quiet, in the warm word colour; its strong button is in the confirm Sheet).
 */
enum class ButtonKind { MAIN, GO, SECOND, QUIET, WARN, QUIET_WARN }

/**
 * The one button of the app (design-system.md § Components; NFR-27: 48 dp or more), the twin of web/src/lib/ui/Button.svelte.
 * It sits on a solid edge that grows on hover and sinks when pressed. Words come in finished; a screen hands them from the
 * text loader.
 *
 * @param icon an icon beside the words (`R.drawable.ic_*`).
 * @param iconOnly only the icon shows; [label] is its name for TalkBack.
 * @param sub a second line under the label: the big button.
 * @param loading the words shown while loading, beside a turning circle; the button stays in place but does nothing.
 * @param chosen a toggle: true is chosen (stays down, shows a check), false is not. Null for a plain button.
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 * @param skip set only by SkipForNow: the `skip` mark the skip check reads.
 * @param name what TalkBack says instead of the words, where several buttons share them (a Remove on every row): start it
 *   with the words, so a spoken command still finds it.
 * @param autofocus takes the focus when it appears: the safe choice of a Sheet (a keyboard user starts there).
 */
@Composable
fun Button(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.MAIN,
    @DrawableRes icon: Int? = null,
    iconOnly: Boolean = false,
    sub: String? = null,
    off: Boolean = false,
    loading: String? = null,
    chosen: Boolean? = null,
    interactionSource: MutableInteractionSource? = null,
    skip: Boolean = false,
    name: String? = null,
    autofocus: Boolean = false,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val motion = LocalMotion.current
    val quiet = kind == ButtonKind.QUIET || kind == ButtonKind.QUIET_WARN
    val showIconOnly = iconOnly && loading == null
    val tight = LocalTightBar.current // big text on a small phone: the words keep their size, the room around them shrinks

    var bg: Color
    var fg: Color
    var border: Color
    val edgeColor: Color
    when (kind) {
        ButtonKind.MAIN -> { bg = Tokens.cPrimary; fg = Tokens.cOnPrimary; edgeColor = Tokens.cPrimaryPress; border = Color.Transparent }
        // An ink outline: in grey the sun face is 1.44 to 1 on the page, so without it the go button reads as off.
        ButtonKind.GO -> { bg = Tokens.cAction; fg = Tokens.cOnAction; edgeColor = Tokens.cActionPress; border = Tokens.cText }
        ButtonKind.SECOND -> { bg = Tokens.cSurface; fg = Tokens.cLink; edgeColor = Tokens.cPrimary; border = Tokens.cPrimary }
        ButtonKind.WARN -> { bg = Tokens.cSurface; fg = Tokens.cMiss; edgeColor = Tokens.cMiss; border = Tokens.cMiss }
        // A faint pill, so it reads as a button.
        ButtonKind.QUIET -> { bg = Tokens.cBg2.copy(alpha = 0.6f); fg = Tokens.cLink; edgeColor = Color.Transparent; border = Color.Transparent }
        ButtonKind.QUIET_WARN -> { bg = Tokens.cBg2.copy(alpha = 0.6f); fg = Tokens.cMiss; edgeColor = Color.Transparent; border = Color.Transparent }
    }
    if (quiet && showIconOnly) border = Tokens.cLink
    val flat = kind == ButtonKind.MAIN || kind == ButtonKind.GO
    if (flat && !off && pressed) bg = lerp(bg, edgeColor, 0.55f)
    else if (flat && !off && hovered) bg = lerp(bg, edgeColor, 0.3f)
    else if (!flat && (hovered || pressed)) bg = Tokens.cBg2
    // Chosen (a toggle that is on): it stays pressed down, shows a check and changes its fill.
    if (chosen == true) when (kind) {
        ButtonKind.WARN, ButtonKind.QUIET_WARN -> { bg = Tokens.cMissFill; fg = Tokens.cText }
        ButtonKind.SECOND, ButtonKind.QUIET -> { bg = Tokens.cIsland1; fg = Tokens.cText; border = Tokens.cText }
        else -> bg = edgeColor
    }
    // Off: flat, dashed, locked colours, no hover or press.
    if (off) { bg = Tokens.cLocked; fg = Tokens.cOnLocked; border = Color.Transparent }

    val depth = when {
        off || quiet -> 0.dp
        chosen == true || pressed -> Tokens.pressDepthDown
        hovered -> Tokens.pressDepth + 2.dp
        else -> Tokens.pressDepth
    }
    val edge by animateDpAsState(depth, tween(motion.durFast, easing = Tokens.easeOut))
    val fill by animateColorAsState(bg, tween(motion.durFade))
    // The face moves down as the edge shrinks; a quiet button dips 2 dp when pressed.
    val shift = if (quiet) (if (pressed && !off) 2.dp else 0.dp) else if (off) 0.dp else Tokens.pressDepth - edge
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val textSize = if (sub != null && !tight) Tokens.textXl else Tokens.textLg
    val iconSize = if (showIconOnly) 24.dp else em(textSize)

    val focus = remember { FocusRequester() }
    if (autofocus) LaunchedEffect(Unit) { focus.requestFocus() }
    val action = Modifier
        .then(if (autofocus) Modifier.focusRequester(focus) else Modifier)
        .then(if (skip) Modifier.testTag("skip") else if (loading != null) Modifier.testTag("status=loading") else Modifier)
        .then(if (showIconOnly || name != null) Modifier.semantics { contentDescription = name ?: label } else Modifier)
        .then(
            if (chosen != null) Modifier.toggleable(chosen, source, null, !off, Role.Button) { if (loading == null) onClick() }
            else Modifier.clickable(source, null, !off, role = Role.Button) { if (loading == null) onClick() },
        )

    Box(modifier.padding(bottom = if (quiet) 0.dp else Tokens.pressDepth), propagateMinConstraints = true) {
        Row(
            Modifier
                .offset(y = shift)
                .drawBehind {
                    if (!off) drawRoundRect(edgeColor, Offset(0f, edge.toPx()), size, CornerRadius(Tokens.radiusMd.toPx()))
                    if (focused) {
                        val ring = Tokens.focusRing.toPx()
                        val out = Tokens.focusGap.toPx() + ring / 2
                        drawRoundRect(
                            Tokens.cFocus, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out),
                            CornerRadius(Tokens.radiusMd.toPx() + out), style = Stroke(ring),
                        )
                    }
                }
                .background(fill, shape)
                .then(if (off) Modifier.dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusMd) else Modifier.border(2.dp, border, shape))
                .then(action)
                .heightIn(min = if (sub != null && !tight) 72.dp else Tokens.tapMin)
                .then(if (showIconOnly) Modifier.size(Tokens.tapMin) else Modifier.widthIn(min = Tokens.tapMin))
                .padding(horizontal = if (showIconOnly) 0.dp else if (tight) Tokens.space1 else Tokens.space5, vertical = if (tight) Tokens.space1 else Tokens.space2),
            horizontalArrangement = Arrangement.spacedBy(if (tight) Tokens.space1 else Tokens.space2, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val words = LocalType.current.display.copy(
                fontSize = textSize, color = fg, textAlign = TextAlign.Center, letterSpacing = 0.01.em,
                // A two-line label never leaves one word alone (AF-24).
                lineBreak = LineBreak.Heading,
                textDecoration = if (quiet && !off && loading == null) TextDecoration.Underline else null,
            )
            if (loading != null) {
                // A state is an icon and words (NFR-26), so an icon-only button shows its words while it loads.
                Spinner(fg, iconSize)
                BasicText(loading, Modifier.weight(1f, fill = false), style = words.copy(textDecoration = null))
            } else {
                // An icon-only toggle has no room for the check: its fill and its sunk edge say it is chosen.
                if (chosen == true && !iconOnly) Icon(R.drawable.ic_check, Modifier.size(iconSize), fg)
                if (icon != null) Icon(icon, Modifier.size(iconSize), fg)
                if (!showIconOnly) {
                    if (sub != null) {
                        Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(label, style = words)
                            BasicText(sub, style = LocalType.current.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, color = fg, textAlign = TextAlign.Center))
                        }
                    } else {
                        BasicText(label, Modifier.weight(1f, fill = false), style = words)
                    }
                }
            }
        }
    }
}
