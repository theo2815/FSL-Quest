package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A part of a page that folds away, the twin of web/src/lib/ui/Disclosure.svelte, such as the students with nothing to
 * follow up on the class progress (SCR-87). Closed, only its line shows, with a chevron that turns when it opens; the
 * whole line is the control, and TalkBack hears whether it expands or collapses. Its content is composed only while
 * open, so nothing folded away is read or checked as if it showed.
 *
 * @param startOpen the gallery shows it open; the app starts it closed.
 * @param interactionSource the gallery hands one that already holds a focus, to show that look standing still.
 */
@Composable
fun Disclosure(
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    startOpen: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val shape = RoundedCornerShape(Tokens.radiusMd)
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space3)) {
        Row(
            Modifier.fillMaxWidth().focusRing(focused, Tokens.radiusMd)
                .background(if (hovered) Tokens.cBg2 else Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape)
                .clickable(source, null, role = Role.Button) { open = !open }
                .semantics { if (open) collapse { open = false; true } else expand { open = true; true } }
                .heightIn(min = Tokens.tapMin).padding(horizontal = Tokens.space4, vertical = Tokens.space2),
            Arrangement.spacedBy(Tokens.space2),
            Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, color = Tokens.cLink)
            BasicText(label, Modifier.weight(1f), style = LocalType.current.body.copy(color = Tokens.cLink, fontWeight = Tokens.weightStrong))
            Icon(R.drawable.ic_chevron_right, Modifier.rotate(if (open) 90f else 0f), color = Tokens.cLink)
        }
        if (open) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space3)) { content() }
    }
}
