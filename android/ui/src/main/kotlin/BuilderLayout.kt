package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A builder (the lesson builder, the exam builder), the twin of web/src/lib/ui/BuilderLayout.svelte: the list to pick
 * from, and the tray of what is picked. On a phone the tray is under the list and the bar (the count and the main
 * button) stays in view under both while they scroll; from 600 dp of AppFrame the tray and the bar are a column beside
 * the list, each side scrolling on its own. It scrolls its own parts, so it sits in `AppFrame(scrolls = false)`.
 *
 * @param trayTitle the tray's title, such as "Picked signs".
 * @param tray the picked items.
 * @param bar the count ("2 of 8 picked") and the main button, with any line about them.
 * @param content the list to pick from.
 */
@Composable
fun BuilderLayout(
    trayTitle: String,
    tray: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val gap = Arrangement.spacedBy(Tokens.space4)
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val trayBox = @Composable {
        Column(
            Modifier.fillMaxWidth().background(Tokens.cSurface, shape).border(3.dp, Tokens.cPrimary, shape).padding(Tokens.space4),
            Arrangement.spacedBy(Tokens.space3),
        ) {
            BasicText(trayTitle, Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.textXl))
            tray()
        }
    }
    // The count and the button share a line while there is room; a longer line about them takes its own.
    val barRow = @Composable { look: Modifier ->
        if (bar != null) FlowRow(
            look.fillMaxWidth(),
            Arrangement.spacedBy(Tokens.space3),
            Arrangement.spacedBy(Tokens.space2),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) { bar() }
    }
    if (LocalFrameWidth.current == FrameWidth.PHONE) {
        Column(modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = Tokens.space4), gap) {
                content()
                trayBox()
            }
            // The same bar as ActionRow's sticky one, so it never hides the last line.
            barRow(
                Modifier.drawBehind { drawLine(Tokens.cLockedEdge, Offset.Zero, Offset(size.width, 0f), 2.dp.toPx()) }
                    .background(Tokens.cBg).padding(top = Tokens.space3),
            )
        }
    } else {
        Row(modifier.fillMaxSize(), Arrangement.spacedBy(Tokens.space5)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), gap) { content() }
            Column(Modifier.width(256.dp).verticalScroll(rememberScrollState()), gap) {
                trayBox()
                barRow(Modifier)
            }
        }
    }
}
