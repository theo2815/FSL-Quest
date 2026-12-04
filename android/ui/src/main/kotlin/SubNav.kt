package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The section links of a class page (Class work, Leaderboard, My results; a teacher's Work, Students, Results), the twin
 * of web/src/lib/ui/SubNav.svelte. The current one has the NavTabs look: the sea pill and a bold ring inside its edge,
 * so it shows in grey, and TalkBack says "selected". A grid above the content on a phone and a tablet (columns of 140 dp
 * at the default text size, so long Cebuano words never stack four links in a column); a side list beside it from
 * 1024 dp of AppFrame.
 *
 * @param label the list's name, such as "Class sections".
 * @param content the section's content, beside the list on a laptop.
 */
@Composable
fun SubNav(label: String, links: List<NavItem>, modifier: Modifier = Modifier, content: (@Composable () -> Unit)? = null) {
    val side = content != null && LocalFrameWidth.current == FrameWidth.LAPTOP
    val list = @Composable { width: Modifier ->
        BoxWithConstraints(width.semantics { isTraversalGroup = true; contentDescription = label }) {
            val gap = Tokens.space2
            val columns = if (side) 1 else ((maxWidth + gap) / (em(Tokens.textMd, 8.75f) + gap)).toInt().coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                for (row in links.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (link in row) Link(link, Modifier.weight(1f))
                    repeat(columns - row.size) { Column(Modifier.weight(1f)) {} }
                }
            }
        }
    }
    if (side) {
        Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space6), Alignment.Top) {
            list(Modifier.width(208.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(Tokens.space4)) { content() }
        }
    } else {
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space4)) {
            list(Modifier.fillMaxWidth())
            if (content != null) content()
        }
    }
}

@Composable
private fun Link(link: NavItem, modifier: Modifier) {
    val source = link.interactionSource ?: remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Tokens.radiusMd)
    Row(
        modifier
            .drawWithContent {
                drawContent()
                val radius = CornerRadius(Tokens.radiusMd.toPx())
                if (link.current) {
                    val ring = 3.dp.toPx()
                    drawRoundRect(Tokens.cPrimary, Offset(ring / 2, ring / 2), Size(size.width - ring, size.height - ring), radius, Stroke(ring))
                }
                // After the current look, so the focus ring wins on the current link too.
                if (focused) {
                    val ring = Tokens.focusRing.toPx()
                    val out = Tokens.focusGap.toPx() + ring / 2
                    drawRoundRect(Tokens.cFocus, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(radius.x + out), Stroke(ring))
                }
            }
            .background(if (link.current) Tokens.cIsland1 else if (hovered) Tokens.cBg2 else Tokens.cSurface, shape)
            .then(if (link.name != null) Modifier.semantics { contentDescription = link.name } else Modifier)
            .selectable(link.current, source, null, role = Role.Tab, onClick = link.onSelect)
            .heightIn(min = Tokens.tapMin)
            .padding(horizontal = Tokens.space2, vertical = Tokens.space1),
        Arrangement.spacedBy(Tokens.space1),
        Alignment.CenterVertically,
    ) {
        if (link.icon != null) Icon(link.icon, Modifier.size(em(Tokens.textMd)))
        BasicText(link.label, Modifier.weight(1f), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong, lineHeight = LocalType.current.display.lineHeight, lineBreak = LineBreak.Heading))
    }
}
