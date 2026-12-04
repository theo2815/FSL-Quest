package ph.fslquest.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * An on and off setting, the twin of web/src/lib/ui/Switch.svelte. The state is also said in words beside it, so it
 * reads in grey and to TalkBack (NFR-26); the whole row is the control (NFR-27). The screen holds the setting and hands
 * it in; [onChange] says the user's flip.
 *
 * @param text a line under the label. @param onWord and [offWord] the words for each state, such as "On" and "Off".
 * @param off it cannot change now, and why, such as "Needs an account".
 * @param interactionSource the gallery hands one that already holds a focus, to show that look standing still.
 */
@Composable
fun Switch(
    label: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    onWord: String,
    offWord: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    off: String? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val type = LocalType.current
    val scale = LocalDensity.current.fontScale
    Layout(
        {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space1)) {
                BasicText(label, style = type.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong))
                if (text != null) BasicText(text, style = type.body)
            }
            // The state word and the switch stay together, so the word never stays behind when the switch drops (AF-9).
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space3), verticalAlignment = Alignment.CenterVertically) {
                if (off != null) InlineStatus(R.drawable.ic_lock, off, Modifier.weight(1f, fill = false), status = "locked")
                else InlineStatus(
                    if (on) R.drawable.ic_circle_check else R.drawable.ic_circle, if (on) onWord else offWord,
                    tone = if (on) Tone.RIGHT else Tone.PLAIN, status = if (on) "on" else "off",
                )
                Track(on, off != null)
            }
        },
        modifier.fillMaxWidth().focusRing(focused, Tokens.radiusMd)
            .background(Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape)
            .toggleable(on, source, null, off == null, Role.Switch, onChange)
            .heightIn(min = Tokens.tapMin).padding(horizontal = Tokens.space3, vertical = Tokens.space2),
    ) { (words, state), constraints ->
        // Side by side while the words keep 12 times the text size, else the state goes under them (NFR-37).
        val width = constraints.maxWidth
        val gap = Tokens.space3.roundToPx()
        val s = state.measure(Constraints(maxWidth = width))
        val side = (12 * Tokens.textMd.value * scale).dp.roundToPx() + gap + s.width <= width
        val w = words.measure(Constraints(maxWidth = if (side) width - gap - s.width else width))
        val height = if (side) maxOf(w.height, s.height) else w.height + Tokens.space2.roundToPx() + s.height
        layout(width, maxOf(height, constraints.minHeight)) {
            if (side) {
                w.placeRelative(0, (height - w.height) / 2)
                s.placeRelative(width - s.width, (height - s.height) / 2)
            } else {
                w.placeRelative(0, 0)
                s.placeRelative(0, w.height + Tokens.space2.roundToPx())
            }
        }
    }
}

/** The switch itself: a pill with a knob that slides right when on; dashed when it cannot change. */
@Composable
private fun Track(on: Boolean, locked: Boolean) {
    val shape = RoundedCornerShape(Tokens.radiusPill)
    val knob by animateDpAsState(if (on) 27.dp else 3.dp, tween(LocalMotion.current.durFast, easing = Tokens.easeOut))
    Box(
        Modifier.size(56.dp, 32.dp)
            .background(if (on) Tokens.cPrimary else Tokens.cLocked, shape)
            .then(
                if (locked) Modifier.dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusPill)
                else Modifier.border(2.dp, if (on) Tokens.cPrimaryPress else Tokens.cText2, shape),
            ),
        Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset(x = knob).size(26.dp).background(Tokens.cSurface, CircleShape)
                .border(2.dp, if (locked) Tokens.cOnLocked else Tokens.cText, CircleShape),
        )
    }
}
