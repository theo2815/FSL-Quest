package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Nothing here yet: why, what to do, and one way forward. The character may stand beside it ([mascotPose], [mascotLine]);
 * the words never depend on it (NFR-23). [icon] and [text] are what to do: an Instruction.
 * @param action the one way forward: a Button.
 */
@Composable
fun EmptyState(
    title: String,
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    mascotPose: String? = null,
    mascotLine: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    // One comfortable card on a wide screen, centred in the page column.
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 512.dp).fillMaxWidth()
                .background(Tokens.cSurface, RoundedCornerShape(Tokens.radiusLg))
                .dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusLg)
                .padding(horizontal = Tokens.space4, vertical = Tokens.space6),
            Arrangement.spacedBy(Tokens.space3),
            Alignment.CenterHorizontally,
        ) {
            if (mascotPose != null) Mascot(pose = mascotPose, line = mascotLine)
            BasicText(
                title, Modifier.semantics { heading() },
                style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em, textAlign = TextAlign.Center),
            )
            Instruction(icon, text, centered = true)
            action?.invoke()
        }
    }
}
