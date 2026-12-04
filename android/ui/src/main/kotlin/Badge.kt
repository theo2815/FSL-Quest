package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A badge (FR-58): its medal, its name, the rule that earns it, and its state in an icon and words. A tile that fills
 * its cell, so a row of badges is one height (AF-20).
 * @param state "Earned" or "Not yet".
 */
@Composable
fun Badge(earned: Boolean, name: String, rule: String, state: String, modifier: Modifier = Modifier, @DrawableRes icon: Int = R.drawable.ic_award) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val center = LocalType.current.body.copy(textAlign = TextAlign.Center)
    Column(
        modifier.fillMaxWidth().testTag(if (earned) "status=earned" else "status=not-earned").semantics(mergeDescendants = true) {}
            .edgeBelow(Tokens.cLockedEdge, 2.dp, Tokens.radiusLg)
            .background(Tokens.cSurface, shape).border(2.dp, Tokens.cLockedEdge, shape)
            .padding(horizontal = Tokens.space3, vertical = Tokens.space4),
        Arrangement.spacedBy(Tokens.space2),
        Alignment.CenterHorizontally,
    ) {
        val medal = Modifier.size(96.dp)
        Box(
            if (earned) medal.edgeBelow(Tokens.cActionPress, Tokens.pressDepth, 48.dp).background(Tokens.cAction, CircleShape).border(3.dp, Tokens.cActionPress, CircleShape)
            else medal.background(Tokens.cLocked, CircleShape).dashedBorder(3.dp, Tokens.cLockedEdge, 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Not yet: the badge's own picture, faded, so it shows what to aim for (AF-21); the words say the state.
            Icon(icon, Modifier.size(Tokens.space7).alpha(if (earned) 1f else 0.6f), if (earned) Tokens.cOnAction else Tokens.cOnLocked)
        }
        BasicText(name, style = LocalType.current.display.copy(fontSize = Tokens.textLg, lineHeight = Tokens.leadingTight.em, textAlign = TextAlign.Center))
        BasicText(rule, style = center.copy(color = Tokens.cText2))
        val ink = if (earned) Tokens.cRight else Tokens.cText
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space1), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (earned) R.drawable.ic_circle_check else R.drawable.ic_circle, Modifier.size(em(Tokens.textMd)), ink)
            BasicText(state, style = center.copy(color = ink, fontWeight = Tokens.weightStrong))
        }
    }
}
