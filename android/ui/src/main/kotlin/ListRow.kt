package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A row button, such as "Remove" or "Allow a redo", on a ListRow or in a Table. Every row button is quiet and compact;
 * the strong button lives only in the confirm Sheet it opens (OS-2). [warn] (a step that changes a student) keeps the
 * warm word colour. [note] is a short line under the button saying what it does. [name]: as Button's, where every row
 * has the same words. [kind]: the row's one visible button, such as "Passed by teacher" (SECOND), as the website's.
 */
data class RowAction(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val warn: Boolean = false,
    val off: Boolean = false,
    val note: String? = null,
    val name: String? = null,
    val kind: ButtonKind? = null,
    val onClick: () -> Unit = {},
)

/**
 * One row of a list, the twin of web/src/lib/ui/ListRow.svelte: class work, a way to practise, an exam item. An icon
 * disc, a title, a line, a status. With [onOpen] the whole row is one control; [off] is dashed and its status says why.
 *
 * @param icon the icon in the disc at the start. Leave it out for a plain row, such as an exam item.
 * @param notes small lines, such as "Class lesson · due Dec 5".
 * @param status the row's state, an icon and words (NFR-26). On an [off] row it says why the row is off.
 * @param calm a teacher's row: a calm sand disc, never an island colour.
 * @param flat a row inside a card: a line above it instead of a box of its own (AF-39).
 * @param below a small picture inside the row, under its lines and inside its tap area, such as a lesson's stars.
 * @param actions row buttons, after [buttons], each with its optional line under it.
 * @param buttons other buttons under the row, such as "Report a camera miss".
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    text: String? = null,
    notes: List<String> = emptyList(),
    status: Mark? = null,
    off: Boolean = false,
    calm: Boolean = false,
    flat: Boolean = false,
    onOpen: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    below: (@Composable () -> Unit)? = null,
    actions: List<RowAction> = emptyList(),
    buttons: (@Composable () -> Unit)? = null,
) {
    val open = onOpen != null && !off
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Tokens.radiusLg)
    // An open row sits on a 4 dp edge that sinks to 1 dp when pressed, as a card does.
    val edge by animateDpAsState(if (open && pressed) 1.dp else 4.dp, tween(LocalMotion.current.durFast, easing = Tokens.easeOut))
    val look = when {
        flat -> Modifier.drawBehind { val y = 1.dp.toPx(); drawLine(Tokens.cLockedEdge, Offset(0f, y), Offset(size.width, y), 2.dp.toPx()) }
            .padding(vertical = Tokens.space3)
        else -> Modifier
            .then(if (open) Modifier.offset(y = 4.dp - edge).edgeBelow(Tokens.cLockedEdge, edge, Tokens.radiusLg) else Modifier)
            .focusRing(focused, Tokens.radiusLg)
            .background(Tokens.cSurface, shape)
            .then(
                if (off) Modifier.dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusLg)
                else Modifier.border(2.dp, if (open && (hovered || pressed)) Tokens.cText2 else Tokens.cLockedEdge, shape),
            )
            .padding(horizontal = Tokens.space4, vertical = Tokens.space3)
    }
    val control = when {
        open -> Modifier.clickable(source, null, role = Role.Button) { onOpen() }
        off -> Modifier.semantics(mergeDescendants = true) { disabled() }
        else -> Modifier
    }
    Column(
        modifier.fillMaxWidth().padding(bottom = if (open && !flat) 4.dp else 0.dp).then(look).heightIn(min = Tokens.tapMin),
        Arrangement.spacedBy(Tokens.space3),
    ) {
        Row(Modifier.fillMaxWidth().then(control), Arrangement.spacedBy(Tokens.space3)) {
            if (icon != null) Box(Modifier.size(48.dp).background(if (calm) Tokens.cBg2 else Tokens.cIsland1, CircleShape), Alignment.Center) {
                Icon(icon, Modifier.size(em(Tokens.textMd)))
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(Tokens.space1)) {
                val type = LocalType.current
                BasicText(title, style = type.display.copy(fontSize = Tokens.textLg, lineHeight = Tokens.leadingTight.em))
                if (text != null) BasicText(text, style = type.body)
                for (note in notes) BasicText(note, style = type.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, color = Tokens.cText2))
                if (status != null) InlineStatus(status)
                below?.invoke()
            }
        }
        if (!open && (buttons != null || actions.isNotEmpty())) RowButtons(actions, Modifier.fillMaxWidth(), stretch = true, before = buttons)
    }
}

/**
 * Row buttons side by side while they fit, each starting from the width of its own words; a row that does not fit
 * wraps. [stretch] (ListRow): the buttons of a line then share what is left, as ActionRow's `fit`, so "Allow a redo"
 * never breaks because a neighbour took an equal share. A Table's buttons keep their own width.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RowButtons(actions: List<RowAction>, modifier: Modifier = Modifier, stretch: Boolean = false, before: (@Composable () -> Unit)? = null) {
    val content = @Composable {
        before?.invoke()
        for (a in actions) {
            ButtonWithNote(a.note) {
                Button(a.label, a.onClick, kind = a.kind ?: if (a.warn) ButtonKind.QUIET_WARN else ButtonKind.QUIET, icon = a.icon, off = a.off, name = a.name)
            }
        }
    }
    if (stretch) ActionRow(modifier, fit = true, content = content)
    else FlowRow(modifier, Arrangement.spacedBy(Tokens.space2), Arrangement.spacedBy(Tokens.space2)) { content() }
}

/** A button with its line under it: the pair is as wide as the button; the line wraps under it and never widens it. */
@Composable
private fun ButtonWithNote(note: String?, button: @Composable () -> Unit) {
    if (note == null) return Box(propagateMinConstraints = true) { button() }
    Layout({
        button()
        BasicText(note, style = LocalType.current.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, color = Tokens.cText2))
    }) { (b, n), constraints ->
        val placed = b.measure(constraints.copy(minHeight = 0))
        val line = n.measure(Constraints(maxWidth = placed.width))
        val gap = Tokens.space1.roundToPx()
        layout(placed.width, placed.height + gap + line.height) {
            placed.placeRelative(0, 0)
            line.placeRelative(0, placed.height + gap)
        }
    }
}
