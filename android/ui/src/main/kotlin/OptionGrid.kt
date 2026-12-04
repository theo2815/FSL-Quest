package ph.fslquest.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ph.fslquest.ui.theme.Tokens

/**
 * The quiz options of Watch & Pick (SCR-13, and its reuse in SCR-27, SCR-37, SCR-56): one column on a phone, two
 * columns from 600 dp of AppFrame, the twin of the website's options list (a grid by the frame's own width, so it
 * follows the text size). The two options of a row share one height, so the marks line up.
 */
@Composable
fun OptionGrid(options: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    val gap = Arrangement.spacedBy(Tokens.space3)
    if (LocalFrameWidth.current == FrameWidth.PHONE) Column(modifier, gap) { options.forEach { it() } }
    else Column(modifier, gap) {
        for (pair in options.chunked(2)) Row(Modifier.height(IntrinsicSize.Min), gap) {
            for (option in pair) Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { option() }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
