package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens

/**
 * The Card layout (welcome, privacy, a result, a start screen), the twin of web/src/lib/ui/CardScreen.svelte: one
 * centred card; the character above it on a phone and a tablet, beside it from 1024 dp of AppFrame. A long card makes
 * the page longer, never cuts its words.
 *
 * @param mascot the character (a Mascot). The card's words never depend on it (NFR-23).
 */
@Composable
fun CardScreen(modifier: Modifier = Modifier, mascot: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val layout = LocalFrameWidth.current
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val card = @Composable { width: Modifier ->
        Column(
            width.widthIn(max = 544.dp).fillMaxWidth()
                .edgeBelow(Tokens.cLockedEdge, 2.dp, Tokens.radiusLg)
                .background(Tokens.cSurface, shape)
                .border(2.dp, Tokens.cLockedEdge, shape)
                .padding(if (layout == FrameWidth.PHONE) Tokens.space4 else Tokens.space5),
            Arrangement.spacedBy(Tokens.space4),
        ) { content() }
    }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (mascot != null && layout == FrameWidth.LAPTOP) {
            // Bao stands at the card's top edge in a narrow column, his line under him, so the two read as one group (AF-7).
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space5)) {
                Box(Modifier.widthIn(max = 192.dp)) { mascot() }
                card(Modifier.weight(1f, fill = false))
            }
        } else {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space4), Alignment.CenterHorizontally) {
                if (mascot != null) mascot()
                card(Modifier)
            }
        }
    }
}
