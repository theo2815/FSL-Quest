package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The 5 marks of FR-24, each an icon and words (design-system.md § Components: marks). */
enum class StopStatus(val mark: String, @DrawableRes val icon: Int) {
    LOCKED("locked", R.drawable.ic_lock),
    NOT_STARTED("not-started", R.drawable.ic_circle),
    IN_PROGRESS("in-progress", R.drawable.ic_circle_dot),
    COMPLETED("completed", R.drawable.ic_circle_check),
    MASTERED("mastered", R.drawable.ic_star),
}

/**
 * A stop on the quest map (FR-24): a disc in its island's colour with its mark, the mark's words and the step's name.
 * Your next stop has a teal ring and says "Next". A locked stop says what opens it and cannot be opened.
 * The disc stop the website had before its island map (UB-15); the island art is the website's for now (IM, owner
 * decision 12: the Android twin is a later plan).
 *
 * @param word the mark's words: "Locked", "In progress".
 * @param name the step: "Lesson 1 · A to E".
 * @param opens on a locked stop: what opens it.
 * @param next the words "Next": this is your next stop.
 * @param needsInternet "Needs internet once": the step is not on this phone yet.
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 */
@Composable
fun PathStop(
    status: StopStatus,
    word: String,
    name: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    opens: String? = null,
    next: String? = null,
    needsInternet: String? = null,
    island: Island = Island.ONE,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val locked = status == StopStatus.LOCKED
    // Locked: flat, dashed, locked colours; no lift or press.
    val depth = when { locked -> 0.dp; pressed -> 1.dp; hovered -> 7.dp; else -> 5.dp }
    val edge by animateDpAsState(depth, tween(LocalMotion.current.durFast, easing = Tokens.easeOut))
    var fill = island.color
    var ink = Tokens.cText
    var rim = Tokens.cText
    when (status) {
        StopStatus.NOT_STARTED -> fill = Tokens.cSurface
        StopStatus.COMPLETED -> fill = Tokens.cRightFill
        StopStatus.MASTERED -> { fill = Tokens.cAction; ink = Tokens.cOnAction; rim = Tokens.cActionPress }
        StopStatus.LOCKED -> { fill = Tokens.cLocked; ink = Tokens.cOnLocked; rim = Tokens.cLockedEdge }
        else -> {}
    }
    val control = if (locked) Modifier.semantics(mergeDescendants = true) { disabled() }
    else Modifier.semantics { if (next != null) selected = true }.clickable(source, null, role = Role.Button, onClick = onOpen)
    val type = LocalType.current
    val small = type.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center)
    Column(
        modifier.testTag("status=${status.mark}").focusRing(focused, Tokens.radiusMd).then(control)
            .sizeIn(minWidth = Tokens.tapMin, minHeight = Tokens.tapMin).padding(Tokens.space2),
        Arrangement.spacedBy(Tokens.space1),
        Alignment.CenterHorizontally,
    ) {
        if (next != null) Row(
            Modifier.background(Tokens.cAction, RoundedCornerShape(Tokens.radiusPill)).padding(horizontal = Tokens.space2),
            Arrangement.spacedBy(Tokens.space1), Alignment.CenterVertically,
        ) {
            Icon(R.drawable.ic_arrow_right, Modifier.size(em(Tokens.textMd)), Tokens.cOnAction)
            BasicText(next, style = type.display.copy(fontSize = Tokens.textMd, color = Tokens.cOnAction))
        }
        Box(
            // The ring of your next stop sits 7 dp outside the disc: room for it under the "Next" pill.
            Modifier.padding(top = if (next != null) 8.dp else 0.dp, bottom = 5.dp).offset(y = 5.dp - edge).size(64.dp)
                .drawBehind {
                    if (edge > 0.dp) drawCircle(rim, size.minDimension / 2, center + Offset(0f, edge.toPx()))
                    // Your next stop: a teal ring around the disc.
                    if (next != null) drawCircle(Tokens.cPrimary, size.minDimension / 2 + 5.dp.toPx(), style = Stroke(4.dp.toPx()))
                }
                .background(fill, CircleShape)
                .then(if (locked) Modifier.dashedBorder(3.dp, rim, 32.dp) else Modifier.border(3.dp, rim, CircleShape)),
            Alignment.Center,
        ) { Icon(status.icon, Modifier.size(32.dp), ink) }
        BasicText(word, Modifier.padding(top = Tokens.space1), style = type.body.copy(fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center))
        BasicText(name, style = small)
        if (locked && opens != null) BasicText(opens, Modifier.widthIn(max = 160.dp), style = small.copy(fontWeight = Tokens.weightBody, color = Tokens.cText2))
        if (needsInternet != null) StatusChip(ChipStatus.NEEDS_INTERNET, needsInternet)
    }
}
