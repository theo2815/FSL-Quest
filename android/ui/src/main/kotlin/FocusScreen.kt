package ph.fslquest.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens

/**
 * The Focus layout of a lesson, a quiz, a camera step or an exam item, the twin of web/src/lib/ui/FocusScreen.svelte:
 * no tabs, one column on a phone and a tablet; from 1024 dp of AppFrame the media on the left and the words on the right.
 *
 * @param head above both columns: the count line ("Sign 2 of 5"), a note.
 * @param media the signer video, the camera, the character.
 * @param wide uses the laptop's width even without media (a summary, an exam review).
 * @param content the words and the buttons.
 */
@Composable
fun FocusScreen(
    modifier: Modifier = Modifier,
    head: (@Composable () -> Unit)? = null,
    media: (@Composable () -> Unit)? = null,
    wide: Boolean = false,
    content: @Composable () -> Unit,
) {
    val two = media != null && LocalFrameWidth.current == FrameWidth.LAPTOP
    val gap = Arrangement.spacedBy(Tokens.space4)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = if (two || (wide && LocalFrameWidth.current == FrameWidth.LAPTOP)) 1024.dp else 640.dp).fillMaxWidth(), gap) {
            if (head != null) head()
            if (two) {
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space6)) {
                    Column(Modifier.weight(1f), gap) { media!!() }
                    Column(Modifier.weight(1f), gap) { content() }
                }
            } else {
                if (media != null) media()
                content()
            }
        }
    }
}
