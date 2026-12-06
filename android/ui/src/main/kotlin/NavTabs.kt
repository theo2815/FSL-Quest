package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A tab of NavTabs or a link of SubNav. Like the website's, it is a callback, not an address: a screen never moves
 * itself; the app's navigation turns the callback into openTab.
 *
 * @param current this page.
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 * @param name what TalkBack says instead of the label, where several items share it (as Button's `name`).
 */
class NavItem(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val current: Boolean = false,
    val interactionSource: MutableInteractionSource? = null,
    val name: String? = null,
    val onSelect: () -> Unit = {},
)

/**
 * The main tabs (Home, Practice, Progress, Settings), the twin of web/src/lib/ui/NavTabs.svelte. AppFrame holds them
 * and decides the layout: bottom tabs on a phone, a rail with the word under the icon from 600 dp, the word beside the
 * icon from 1024 dp. Each tab has an icon; this page has the sea pill and the dark word.
 *
 * @param label the tabs' name for TalkBack, such as "Main tabs".
 */
@Composable
fun NavTabs(label: String, tabs: List<NavItem>, modifier: Modifier = Modifier) {
    val layout = LocalFrameWidth.current
    val group = modifier.semantics { isTraversalGroup = true; contentDescription = label }.background(Tokens.cSurface)
    if (layout == FrameWidth.PHONE) {
        // No gap and a thin edge: each word gets its whole quarter, so "Pagsasanay" fits on one line from 320 dp.
        Row(
            group.fillMaxWidth()
                // Inside the bar: centred on its top edge, half the line painted over the content's last pixels (UB-42).
                .drawBehind { val y = 1.dp.toPx(); drawLine(Tokens.cLockedEdge, Offset(0f, y), Offset(size.width, y), 2.dp.toPx()) }
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(Tokens.space1),
        ) {
            for (tab in tabs) Tab(tab, layout, Modifier.weight(1f))
        }
    } else {
        val wide = layout == FrameWidth.LAPTOP
        Column(
            group.fillMaxHeight()
                .drawBehind { drawLine(Tokens.cLockedEdge, Offset(size.width, 0f), Offset(size.width, size.height), 2.dp.toPx()) }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                .width(if (wide) 224.dp else 104.dp)
                .padding(horizontal = Tokens.space2, vertical = Tokens.space4),
            Arrangement.spacedBy(Tokens.space1),
        ) {
            for (tab in tabs) Tab(tab, layout, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Tab(tab: NavItem, layout: FrameWidth, modifier: Modifier) {
    val source = tab.interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val pill = when {
        pressed -> Tokens.cSeaDeep
        tab.current -> Tokens.cIsland1
        hovered -> Tokens.cBg2
        else -> null
    }
    val wide = layout == FrameWidth.LAPTOP
    val words = LocalType.current.body.copy(
        fontSize = if (wide) Tokens.textMd else Tokens.textSm,
        fontWeight = Tokens.weightStrong,
        color = if (tab.current) Tokens.cText else Tokens.cText2,
        lineHeight = LocalType.current.display.lineHeight,
        textAlign = if (wide) TextAlign.Start else TextAlign.Center,
    )
    val icon = @Composable { width: Modifier ->
        Box(
            width.then(if (pill != null) Modifier.background(pill, RoundedCornerShape(Tokens.radiusPill)) else Modifier).padding(vertical = Tokens.space1),
            contentAlignment = Alignment.Center,
        ) { if (tab.icon != null) Icon(tab.icon, Modifier.size(em(words.fontSize, 1.5f))) }
    }
    val tap = modifier
        .offset(y = if (pressed) 2.dp else 0.dp)
        // The ring hugs the tab, so the first and last tab keep their whole ring inside the thin edge of the bar.
        .drawWithContent {
            drawContent()
            if (focused) {
                val ring = Tokens.focusRing.toPx()
                drawRoundRect(Tokens.cFocus, Offset(ring / 2, ring / 2), size.copy(size.width - ring, size.height - ring), CornerRadius(Tokens.radiusMd.toPx()), style = Stroke(ring))
            }
        }
        .then(if (tab.name != null) Modifier.semantics { contentDescription = tab.name } else Modifier)
        .selectable(tab.current, source, null, role = Role.Tab, onClick = tab.onSelect)
        .heightIn(min = Tokens.tapMin)
    if (wide) {
        Row(tap.padding(Tokens.space2), Arrangement.spacedBy(Tokens.space3), Alignment.CenterVertically) {
            icon(Modifier.width(56.dp))
            BasicText(tab.label, Modifier.weight(1f), style = words)
        }
    } else {
        Column(tap.padding(vertical = if (layout == FrameWidth.PHONE) Tokens.space1 else Tokens.space2), Arrangement.spacedBy(Tokens.space1), Alignment.CenterHorizontally) {
            // The pill is 64 dp when there is room and shrinks to the icon at large text, so 4 tabs fit 320 dp at 200%.
            icon(Modifier.widthIn(max = 64.dp).fillMaxWidth())
            // Room for two lines under every icon on a phone, so the bar keeps one height and the icons stay in line.
            BasicText(tab.label, Modifier.fillMaxWidth(), style = words, minLines = if (layout == FrameWidth.PHONE) 2 else 1)
        }
    }
}
