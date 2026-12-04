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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A course island 1 to 4, a class the user joined (the sun colour, so it never looks like a course island) or a class
 * the user teaches (calm sand). Each has its own icon, so the four islands differ in grey too, not by colour only (AF-23).
 */
enum class Island(val color: Color, @DrawableRes val icon: Int) {
    ONE(Tokens.cIsland1, R.drawable.ic_type),
    TWO(Tokens.cIsland2, R.drawable.ic_message_circle),
    THREE(Tokens.cIsland3, R.drawable.ic_graduation_cap),
    FOUR(Tokens.cIsland4, R.drawable.ic_heart_pulse),
    CLASS(Tokens.cIsland5, R.drawable.ic_users),
    TEACH(Tokens.cBg2, R.drawable.ic_graduation_cap),
}

/**
 * A course card, the twin of web/src/lib/ui/CourseCard.svelte: one island per card and the whole card is one control.
 * A locked card is dashed, shows a lock and says what opens it (FR-22, FR-23); "You are here" is a thick teal border,
 * and its mark says it in words.
 *
 * @param text the line under the title. On a locked card: what opens it.
 * @param marks the marks under the line: an icon and words each (NFR-26).
 * @param progress how much of the course is done, 0 to 100 (FR-65): a bar under [text], which says it in words.
 * @param loading the words while the card loads, beside a turning circle; tan blocks stand in for the title and line.
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 */
@Composable
fun CourseCard(
    title: String,
    text: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    marks: List<Mark> = emptyList(),
    progress: Int? = null,
    @DrawableRes icon: Int? = null,
    island: Island = Island.ONE,
    current: Boolean = false,
    locked: Boolean = false,
    loading: String? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val open = !locked && loading == null
    val depth = when {
        !open -> if (locked) 0.dp else Tokens.pressDepth
        pressed -> Tokens.pressDepthDown
        hovered -> Tokens.pressDepth + 2.dp
        else -> Tokens.pressDepth
    }
    // The card sinks as its edge shrinks, like a button.
    val edge by animateDpAsState(depth, tween(LocalMotion.current.durFast, easing = Tokens.easeOut))
    val shape = RoundedCornerShape(Tokens.radiusLg)
    // Pressed: the border goes ink and the face sand, so it differs from rest in grey too.
    val face = when { locked -> Tokens.cLocked; open && pressed -> Tokens.cBg; else -> Tokens.cSurface }
    val ink = if (locked) Tokens.cOnLocked else Tokens.cText
    val border = when {
        locked -> Modifier.dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusLg)
        current -> Modifier.border(3.dp, Tokens.cPrimary, shape)
        open && pressed -> Modifier.border(2.dp, Tokens.cText, shape)
        open && hovered -> Modifier.border(2.dp, Tokens.cText2, shape)
        else -> Modifier.border(2.dp, Tokens.cLockedEdge, shape)
    }
    val control = when {
        open -> Modifier.semantics { if (current) selected = true }.clickable(source, null, role = Role.Button, onClick = onOpen)
        locked -> Modifier.semantics(mergeDescendants = true) { disabled() }
        else -> Modifier.semantics(mergeDescendants = true) {}
    }
    Column(
        modifier.fillMaxWidth().padding(bottom = if (locked) 0.dp else Tokens.pressDepth)
            .offset(y = if (locked) 0.dp else Tokens.pressDepth - edge)
            .focusRing(focused, Tokens.radiusLg)
            .edgeBelow(Tokens.cLockedEdge, edge, Tokens.radiusLg)
            .clip(shape).background(face).then(border).then(control)
            .heightIn(min = Tokens.tapMin),
    ) {
        val art = when { loading != null -> Tokens.cLockedEdge; locked -> Tokens.cLocked; else -> island.color }
        Box(Modifier.fillMaxWidth().heightIn(min = 96.dp).background(art), Alignment.Center) {
            if (loading == null) Icon(if (locked) R.drawable.ic_lock else icon ?: island.icon, Modifier.size(48.dp), ink)
        }
        Column(Modifier.fillMaxWidth().padding(Tokens.space4), Arrangement.spacedBy(Tokens.space2)) {
            if (loading != null) return@Column Loading(loading, blocks = 2)
            val type = LocalType.current
            BasicText(title, style = type.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em, color = ink))
            BasicText(text, style = type.body.copy(color = if (locked) Tokens.cOnLocked else Tokens.cText2))
            // The bare bar: [text] above already says it in words.
            if (progress != null) Box(Modifier.clearAndSetSemantics {}) { ProgressBar(progress, 100, text, time = true) }
            for (mark in marks) {
                val color = when {
                    locked -> Tokens.cOnLocked
                    mark.tone == Tone.RIGHT || mark.tone == Tone.MISS -> null
                    current -> Tokens.cLink
                    else -> Tokens.cText
                }
                InlineStatus(mark, color = color)
            }
        }
    }
}
