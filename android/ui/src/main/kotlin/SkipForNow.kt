package ph.fslquest.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * "Skip for now" (FR-45, NFR-28), the twin of web/src/lib/ui/SkipForNow.svelte: on every camera step, always shown,
 * always works, with the camera on, off, refused or broken. It has no off state and no loading state: there is no
 * parameter for either. [CameraStep] draws it; a screen never places it on its own.
 *
 * @param label "Skip for now".
 * @param sub a second line on the button: "Counts as not passed", "Saved as Skipped (camera)".
 * @param note a line said before the button: "In the Final Quest, a skip counts as not passed."
 * @param main the main button of the step (when the camera cannot be used).
 * @param interactionSource the gallery hands one that already holds a hover, focus or press, to show that look standing still.
 * @param name what TalkBack says instead of the words where several skips share a page (the gallery); it starts with them.
 */
@Composable
fun SkipForNow(
    label: String,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    sub: String? = null,
    note: String? = null,
    main: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    name: String? = null,
) {
    Column(modifier, Arrangement.spacedBy(Tokens.space2)) {
        if (note != null) SkipNote(note)
        // One width for Skip on every camera step: the step's own button width, capped as in ActionRow, so the stack
        // never jumps between a full-width button and a shrink-wrapped one.
        Button(
            label, onSkip, Modifier.widthIn(max = 384.dp).fillMaxWidth(), kind = if (main) ButtonKind.MAIN else ButtonKind.SECOND,
            icon = R.drawable.ic_skip_forward, sub = sub, interactionSource = interactionSource, skip = true, name = name,
        )
    }
}

@Composable
private fun SkipNote(note: String) = Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space1)) {
    Icon(R.drawable.ic_info, Modifier.padding(top = 2.dp).size(em(Tokens.textMd)), Tokens.cText2)
    BasicText(note, style = LocalType.current.body.copy(color = Tokens.cText2, fontWeight = Tokens.weightStrong))
}

/**
 * Every camera step is one CameraStep (design-system.md § Part B), the twin of web/src/lib/ui/CameraStep.svelte: what
 * it holds, then "Skip for now" under it, never on the camera view and never behind the character (FR-45, NFR-28). A
 * screen cannot forget the skip. The parameters it shares with [SkipForNow] go to the skip.
 *
 * @param actions the step's own buttons: they and "Skip for now" share one bar (`ActionRow(sticky = true)`). In an
 *   AppFrame the frame pins it under its scrolling part ([LocalPinnedBar]), so both stay in view on a phone. The pinned
 *   bar then carries the step's mark, since the frame, not the step, holds it.
 * @param row the step's own buttons when they keep their own row above "Skip for now". With big text on a small upright
 *   phone they too, or "Skip for now" alone, are one tight bar the frame pins, and [note] is said above it (NFR-25).
 */
@Composable
fun CameraStep(
    label: String,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    sub: String? = null,
    note: String? = null,
    main: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    name: String? = null,
    actions: (@Composable () -> Unit)? = null,
    row: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val pin = LocalPinnedBar.current?.takeIf { actions != null || it.tight }
    val tight = pin?.tight == true
    val skip = @Composable { SkipForNow(label, onSkip, sub = sub, note = note.takeIf { !tight }, main = main, interactionSource = interactionSource, name = name) }
    Column(modifier.fillMaxWidth().then(if (pin == null) Modifier.testTag("camera-step") else Modifier), Arrangement.spacedBy(Tokens.space4)) {
        content()
        if (tight && note != null) SkipNote(note) // the bar has no room for it
        if (pin == null) {
            if (actions != null) ActionRow(sticky = true) { actions(); skip() }
            else {
                if (row != null) ActionRow(content = row)
                skip()
            }
        }
    }
    if (pin != null) {
        val bar by rememberUpdatedState(@Composable {
            CompositionLocalProvider(LocalTightBar provides tight) {
                ActionRow(Modifier.testTag("camera-step"), sticky = true) { (actions ?: row)?.invoke(); skip() }
            }
        })
        DisposableEffect(pin) {
            pin.bar = { bar() }
            onDispose { pin.bar = null }
        }
    }
}
