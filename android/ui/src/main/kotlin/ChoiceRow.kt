package ph.fslquest.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * One choice in a list, the twin of web/src/lib/ui/ChoiceRow.svelte: one of many (a radio button) or many of many
 * ([many]: a tick box). The whole row is the control, so it is 48 dp tall or more (NFR-27). A group of choices goes in a
 * `Group`, whose title names them. The screen holds which is chosen and hands it in; [onChange] says the user's pick.
 *
 * @param sub a second line, an icon and words, such as "Locked on your map. You can still pick it."
 * @param off it cannot be picked; [sub] says why, such as "Already assigned, due Dec 6".
 * @param interactionSource the gallery hands one that already holds a focus, to show that look standing still.
 */
@Composable
fun ChoiceRow(
    label: String,
    chosen: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    many: Boolean = false,
    sub: Mark? = null,
    off: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val ink = if (off) Tokens.cOnLocked else Tokens.cText
    // Chosen: a thick teal border and a sand fill beside the mark, so it reads in grey too.
    val look = when {
        off -> Modifier.background(Tokens.cLocked, shape).dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusMd)
        chosen -> Modifier.background(Tokens.cBg2, shape).border(3.dp, Tokens.cPrimary, shape)
        else -> Modifier.background(Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape)
    }
    val control = if (many) Modifier.toggleable(chosen, source, null, !off, Role.Checkbox, onChange)
    else Modifier.selectable(chosen, source, null, !off, Role.RadioButton) { onChange(true) }
    Row(
        modifier.fillMaxWidth().focusRing(focused, Tokens.radiusMd).then(look).then(control)
            .heightIn(min = Tokens.tapMin).padding(horizontal = Tokens.space3, vertical = Tokens.space2),
        Arrangement.spacedBy(Tokens.space3),
        Alignment.CenterVertically,
    ) {
        Tick(many, chosen, if (off) Tokens.cOnLocked else if (chosen) Tokens.cPrimary else Tokens.cText2)
        val words = LocalType.current.body.copy(fontWeight = Tokens.weightStrong, color = ink)
        if (sub == null) BasicText(label, style = words)
        else Column(verticalArrangement = Arrangement.spacedBy(Tokens.space1)) {
            BasicText(label, style = words)
            InlineStatus(sub, color = if (off) Tokens.cOnLocked else null)
        }
    }
}

/** The radio circle or the tick box, 24 dp: a dot or a tick when chosen. */
@Composable
private fun Tick(many: Boolean, chosen: Boolean, color: Color) {
    val shape = if (many) RoundedCornerShape(Tokens.radiusSm) else CircleShape
    Box(
        Modifier.size(24.dp).background(if (many && chosen) color else Tokens.cSurface, shape).border(2.dp, color, shape),
        Alignment.Center,
    ) {
        if (chosen && many) Icon(R.drawable.ic_check, Modifier.size(18.dp), Tokens.cOnPrimary)
        if (chosen && !many) Box(Modifier.size(12.dp).background(color, CircleShape))
    }
}
