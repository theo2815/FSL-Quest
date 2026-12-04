package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** ready: the guide box. signing: the hold ring at the bottom. no-hands: no try is used (FR-51). */
enum class CameraState { READY, SIGNING, NO_HANDS, OFF, GETTING_READY }

/**
 * The camera frame of Sign Check (design-system.md § Part B; FR-50, FR-51, FR-54), the twin of
 * web/src/lib/ui/CameraFrame.svelte. In S1 it never turns a camera on: the view is a still grey box. The hand guide is
 * a plain box, never a drawn hand (FR-21). The camera-on mark shows the whole time the camera is on. Put it in a
 * [CameraStep], which draws "Skip for now" under it.
 *
 * @param text the words in the guide box: "Hold your hands inside this box", "Sign A now", or what happened.
 * @param camera "Camera on", or "Camera off" when the state is off.
 * @param mirror "Mirror view" (FR-50); not shown while the camera is off.
 * @param tries the tries mark: "Try 1 of 3", "No try used".
 * @param ring the bottom centre: the [HoldRing] while signing.
 */
@Composable
fun CameraFrame(
    state: CameraState,
    text: String,
    camera: String,
    modifier: Modifier = Modifier,
    mirror: String? = null,
    tries: String? = null,
    ring: (@Composable () -> Unit)? = null,
) {
    val off = state == CameraState.OFF
    // Getting ready: a lighter view than the slate camera box, so the wait does not read as a dull dead screen.
    val ready = state == CameraState.GETTING_READY
    val ink = if (ready) Tokens.cText else Tokens.cOnPrimary
    val body = LocalType.current.body
    Layout(
        {
            // The two tags stay on one line (FR-50, FR-54): in a narrow frame or a long language each wraps its own words.
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2), Alignment.CenterVertically) {
                if (mirror != null && !off) Tag(mirror, Modifier.weight(1f, fill = false), R.drawable.ic_eye)
                Box(Modifier.weight(1f), Alignment.CenterEnd) { StatusChip(if (off) ChipStatus.CAMERA_OFF else ChipStatus.CAMERA_ON, camera) }
            }
            Box(
                Modifier.padding(horizontal = Tokens.space3)
                    .dashedBorder(3.dp, if (off) Tokens.cLockedEdge else ink, Tokens.radiusLg)
                    .padding(vertical = Tokens.space5, horizontal = Tokens.space3),
                Alignment.Center,
            ) {
                when (state) {
                    CameraState.NO_HANDS -> Alert(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        InlineStatus(R.drawable.ic_eye_off, text, status = "no-hands", color = Tokens.cText)
                    }
                    CameraState.GETTING_READY -> Alert { Loading(text, color = Tokens.cText) }
                    else -> BasicText(text, style = body.copy(color = ink, fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center))
                }
            }
            // Centred in every state: the hold ring sits bottom centre, where a signer looking at their hands still sees
            // it, and the tries tag keeps one place from ready to signing.
            FlowRow(
                Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space2, Alignment.CenterHorizontally), Arrangement.spacedBy(Tokens.space2),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                ring?.invoke()
                if (tries != null) Tag(tries)
            }
        },
        modifier.fillMaxWidth().minAspect(0.75f) // grows taller when the text is large: nothing is cut
            .clip(RoundedCornerShape(Tokens.radiusLg)).background(if (ready) Tokens.cIsland1 else Tokens.cText2).padding(Tokens.space3),
    ) { (top, guide, bottom), constraints ->
        // The guide box takes the height the top and bottom rows leave.
        val gap = Tokens.space3.roundToPx()
        val free = constraints.copy(minHeight = 0)
        val t = top.measure(free)
        val b = bottom.measure(free)
        val g = guide.measure(Constraints(constraints.maxWidth, constraints.maxWidth, (constraints.minHeight - t.height - b.height - 2 * gap).coerceAtLeast(0)))
        val height = maxOf(constraints.minHeight, t.height + g.height + b.height + 2 * gap)
        layout(constraints.maxWidth, height) {
            t.place(0, 0)
            g.place(0, t.height + gap)
            b.place(0, height - b.height)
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

/** What happened, on a white box over the camera view. */
@Composable
private fun Alert(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Box(
    modifier.background(Tokens.cSurface, RoundedCornerShape(Tokens.radiusMd)).padding(horizontal = Tokens.space3, vertical = Tokens.space2),
) { content() }
