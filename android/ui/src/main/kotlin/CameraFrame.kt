package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import ph.fslquest.ui.theme.Type

/**
 * ready: the words to hold the hands in view. hands-seen: the checker sees hands; no try is used yet. signing: the sign
 * asked for. no-hands: no try is used (FR-51).
 */
enum class CameraState { READY, HANDS_SEEN, SIGNING, NO_HANDS, OFF, GETTING_READY }

/**
 * The camera frame of Sign Check (design-system.md § Part B; FR-50, FR-51, FR-54), the twin of
 * web/src/lib/ui/CameraFrame.svelte. `:ui` draws the frame, the strip and the picture slot; `:app` hands in the preview
 * composable and `:signcheck` owns the camera; `:ui` never imports `:signcheck`. There is no guide box (owner,
 * 2026-12-11): the words sit in a solid strip along the bottom edge and never cover the middle. The slot draws no hand
 * and no live words. The camera-on mark shows the whole time the camera is on. Put it in a [CameraStep], which draws
 * "Skip for now" under it.
 *
 * @param text the words in the strip: "Hold your hands where the camera can see them.", "Sign A now", or what happened.
 * @param camera "Camera on", or "Camera off" when the state is off or [cameraOff] is set.
 * @param cameraOff getting ready, and the camera is not open yet.
 * @param mirror "Mirror view" (FR-50); not shown while the camera is off.
 * @param tries the tries mark: "Try 1 of 3", "No try used".
 * @param mirrorPreview turns [preview] into a mirror (FR-50); false when the picture handed in is mirrored already.
 * @param preview the live picture, behind the words; not drawn while the camera is off or getting ready.
 * @param ring drawn before the signing words; hidden from TalkBack, the words carry the meaning.
 * @param dark the dark room's message (dark-room-message-2), also before a try; null when there is light. It sits under the
 *   tags, above the middle of the picture. On a phone with its text at 200% there is no room there: it takes the strip's
 *   place, and the tries mark goes up to the other tags.
 * @param sayDark TalkBack says [dark] when it comes; false when it was said on the screen before.
 * @param opensInView with big text on a small upright phone the page jumps to the frame, once, when the screen opens and
 *   not all of it is above the pinned bar (NFR-25). Elsewhere the move could take "Skip for now" out of view.
 */
@Composable
fun CameraFrame(
    state: CameraState,
    text: String,
    camera: String,
    modifier: Modifier = Modifier,
    mirror: String? = null,
    tries: String? = null,
    mirrorPreview: Boolean = true,
    preview: (@Composable () -> Unit)? = null,
    ring: (@Composable () -> Unit)? = null,
    cameraOff: Boolean = false,
    dark: String? = null,
    sayDark: Boolean = true,
    opensInView: Boolean = false,
) {
    val off = state == CameraState.OFF
    val bubble = dark?.takeIf { !off }
    val tight = LocalTightFrame.current
    val inStrip = bubble != null && tight
    Box(
        (if (opensInView) modifier.then(opensAtItself()) else modifier).fillMaxWidth().minAspect(0.75f) // grows taller when the text is large: nothing is cut
            // Getting ready: a lighter view than the slate camera box, so the wait does not read as a dull dead screen.
            .clip(RoundedCornerShape(Tokens.radiusLg)).background(if (state == CameraState.GETTING_READY) Tokens.cIsland1 else Tokens.cText2),
        propagateMinConstraints = true,
    ) {
        if (preview != null && !off && state != CameraState.GETTING_READY) {
            Box(
                Modifier.matchParentSize().clearAndSetSemantics { testTag = "camera-picture" }
                    .then(if (mirrorPreview) Modifier.graphicsLayer { scaleX = -1f } else Modifier),
                Alignment.Center,
            ) { preview() }
        }
        Layout(
            {
                // The two tags stay on one line (FR-50, FR-54): in a narrow frame or a long language each wraps its own words.
                // On a phone with its text at 200% they go one under the other, so no word breaks in the middle.
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space3)) {
                    if (tight) FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(Tokens.space2)) {
                        if (mirror != null && !off) Tag(mirror, icon = R.drawable.ic_eye)
                        CameraMark(off || cameraOff, camera)
                        if (inStrip && tries != null) Tag(tries) // the message needs all the room under the middle
                    } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2), Alignment.CenterVertically) {
                        if (mirror != null && !off) Tag(mirror, Modifier.weight(1f, fill = false), R.drawable.ic_eye)
                        Box(Modifier.weight(1f), Alignment.CenterEnd) { CameraMark(off || cameraOff, camera) }
                    }
                    if (bubble != null && !inStrip) DarkBubble(bubble, sayDark)
                }
                // The tries tag sits beside the strip, and under it when that leaves the strip under 12rem (as the website).
                FlowRow(
                    Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2, Alignment.CenterHorizontally), Arrangement.spacedBy(Tokens.space2),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (bubble != null && inStrip) DarkBubble(bubble, sayDark)
                    else Strip(state, text, quiet = bubble != null, Modifier.weight(1f).widthIn(min = em(192.sp, 1f)), ring)
                    if (tries != null && !inStrip) Tag(tries)
                }
            },
            Modifier.fillMaxWidth().padding(Tokens.space3),
        ) { (top, bottom), constraints ->
            // The height between the two rows stays empty: the picture shows there.
            val free = constraints.copy(minHeight = 0)
            val t = top.measure(free)
            val b = bottom.measure(free)
            val gap = Tokens.space3.roundToPx()
            // With the dark message each row also stays on its own side of the middle.
            val height = maxOf(constraints.minHeight, t.height + b.height + gap, if (bubble != null) maxOf(2 * t.height, 2 * b.height + gap) else 0)
            layout(constraints.maxWidth, height) {
                t.place(0, 0)
                b.place(0, height - b.height)
            }
        }
    }
}

/** See `opensInView` of [CameraFrame]. */
@Composable
private fun opensAtItself(): Modifier {
    val pin = LocalPinnedBar.current?.takeIf { it.tight && it.bar != null }
    val frame = remember { arrayOfNulls<LayoutCoordinates>(1) } // not a state: it is written while the page is laid out
    var opened by rememberSaveable { mutableStateOf(false) } // kept when the phone is turned or the text size changes
    LaunchedEffect(pin) {
        if (pin == null || opened) return@LaunchedEffect
        withFrameNanos {} // the page is laid out above the bar by then
        opened = true
        frame[0]?.let { pin.show(it) }
    }
    return Modifier.onPlaced { frame[0] = it }
}

@Composable
private fun CameraMark(off: Boolean, text: String) = StatusChip(if (off) ChipStatus.CAMERA_OFF else ChipStatus.CAMERA_ON, text)

/** The words along the bottom edge. Solid, never see-through, so they keep their contrast over any picture (NFR-24). */
@Composable
private fun Strip(state: CameraState, text: String, quiet: Boolean, modifier: Modifier, ring: (@Composable () -> Unit)?) {
    val fill = when (state) {
        CameraState.HANDS_SEEN -> Tokens.cRightFill
        CameraState.NO_HANDS, CameraState.GETTING_READY -> Tokens.cSurface
        else -> Tokens.cText
    }
    // With the dark message on, only that is spoken: "too dark" is not said twice.
    val live = if (!quiet && (state == CameraState.HANDS_SEEN || state == CameraState.NO_HANDS)) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    Box(
        modifier.then(live).background(fill, RoundedCornerShape(Tokens.radiusMd)).padding(horizontal = Tokens.space3, vertical = Tokens.space2),
        Alignment.Center,
    ) {
        when (state) {
            CameraState.HANDS_SEEN -> InlineStatus(R.drawable.ic_eye, text, tone = Tone.RIGHT, status = "hands-seen", color = Tokens.cText)
            CameraState.NO_HANDS -> InlineStatus(R.drawable.ic_eye_off, text, status = "no-hands", color = Tokens.cText)
            CameraState.GETTING_READY -> Loading(text, color = Tokens.cText)
            else -> Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.CenterVertically) {
                if (state == CameraState.SIGNING && ring != null) Box(Modifier.width(IntrinsicSize.Max).clearAndSetSemantics {}) { ring() }
                BasicText(text, style = LocalType.current.body.copy(color = Tokens.cOnPrimary, fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center))
            }
        }
    }
}

/** The dark room's message: solid, with an ink edge, so the words keep their contrast on any picture (NFR-24). */
@Composable
private fun DarkBubble(text: String, say: Boolean) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val type = LocalType.current
    val small = type.body.copy(fontSize = if (LocalFrameWidth.current == FrameWidth.PHONE) Tokens.textSm else Tokens.textMd, lineHeight = Tokens.leadingTight.em)
    Box(
        Modifier.fillMaxWidth().semantics { testTag = "live-bubble"; if (say) liveRegion = LiveRegionMode.Polite }
            .background(Tokens.cSurface, shape).border(2.dp, Tokens.cText, shape).padding(horizontal = Tokens.space3, vertical = Tokens.space2),
    ) {
        CompositionLocalProvider(LocalType provides Type(small, type.display)) {
            InlineStatus(R.drawable.ic_eye_off, text, status = "live-dark", color = Tokens.cText)
        }
    }
}

/** A dark pill on the camera view: "Mirror view", "Try 1 of 3". */
@Composable
private fun Tag(text: String, modifier: Modifier = Modifier, icon: Int? = null) = Row(
    modifier.semantics(mergeDescendants = true) {}.background(Tokens.cText, RoundedCornerShape(Tokens.radiusPill))
        .padding(horizontal = Tokens.space3, vertical = Tokens.space1),
    Arrangement.spacedBy(Tokens.space1), Alignment.CenterVertically,
) {
    val style = LocalType.current.body.copy(fontSize = Tokens.textSm, fontWeight = Tokens.weightStrong, color = Tokens.cOnPrimary)
    if (icon != null) Icon(icon, Modifier.size(em(Tokens.textSm)), Tokens.cOnPrimary)
    BasicText(text, style = style)
}
