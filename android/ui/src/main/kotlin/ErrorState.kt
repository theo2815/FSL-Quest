package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Something went wrong: what happened and what to do, in plain words, with a way forward and no code (NFR-33). Warm,
 * never alarm red.
 * @param actions one or two Buttons: the way forward. Left out only where the page itself gives one (a Skip, a sheet's buttons).
 */
@Composable
fun ErrorState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_triangle_exclamation_point,
    actions: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    BoxWithConstraints(
        modifier.testTag("status=error").semantics { liveRegion = LiveRegionMode.Polite }
            .background(Tokens.cSurface, shape).border(3.dp, Tokens.cMiss, shape).padding(Tokens.space4),
    ) {
        val mark = @Composable { Icon(icon, Modifier.size(Tokens.space6), Tokens.cMiss) }
        val body = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2)) {
                    BasicText(title, Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
                    BasicText(text, style = LocalType.current.body)
                }
                if (actions != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space2)) { actions() }
            }
        }
        // The words drop under the icon when they get less than 12 times the text size beside it.
        if (maxWidth - Tokens.space6 - Tokens.space3 >= Tokens.textMd.value.dp * 12f * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space3)) { mark(); Column(Modifier.fillMaxWidth()) { body() } }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) { mark(); body() }
        }
    }
}
