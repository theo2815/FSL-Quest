package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The next step on Home and the quest map, the twin of web/src/lib/ui/NextStep.svelte: a label, the lesson's name and
 * the game button, full width (FR-24).
 *
 * @param label such as "Your next step". @param name the lesson's name. @param action the button's words ("Start").
 * @param instruction the card is the screen's instruction (no "Tap ..." line beside it), so it stays in view with the
 *   character hidden (NFR-23, AF-26).
 */
@Composable
fun NextStep(
    label: String,
    name: String,
    action: String,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_play,
    instruction: Boolean = false,
) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val type = LocalType.current
    Column(
        modifier.fillMaxWidth().then(if (instruction) Modifier.testTag("instruction") else Modifier)
            .semantics { isTraversalGroup = true }
            .background(Tokens.cSurface, shape).border(3.dp, Tokens.cPrimary, shape).padding(Tokens.space4),
        Arrangement.spacedBy(Tokens.space3),
    ) {
        BasicText(label, style = type.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2))
        BasicText(name, Modifier.semantics { heading() }, style = type.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em))
        Button(action, onStart, Modifier.fillMaxWidth(), kind = ButtonKind.GO, icon = icon)
    }
}
