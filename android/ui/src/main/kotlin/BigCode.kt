package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * The class code (FR-72, FR-73), the twin of web/src/lib/ui/BigCode.svelte: large, letters spaced so each one can be read
 * out. Off is struck through and said in words, never by colour alone (NFR-26). With [label] it stands in its own box.
 *
 * @param label the box's title, such as "Class code". Leave it out inside a sheet that has its own title.
 * @param off the code is off: nobody new can join.
 * @param state the state in words, such as "Code on. New students can join." It must be given when the code is off.
 * @param copy the words of the copy button. Hidden while the code is off, so nobody hands out a code that cannot be used (AF-9).
 * @param buttons more buttons beside "Copy code", such as "Code tools".
 */
@Composable
fun BigCode(
    code: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    off: Boolean = false,
    state: String? = null,
    copy: String? = null,
    onCopy: () -> Unit = {},
    buttons: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Tokens.radiusLg)
    val type = LocalType.current
    val box = if (label == null) Modifier else Modifier.semantics { isTraversalGroup = true }
        .background(Tokens.cSurface, shape).border(3.dp, Tokens.cPrimary, shape).padding(Tokens.space4)
    Column(modifier.fillMaxWidth().then(box), Arrangement.spacedBy(Tokens.space3)) {
        if (label != null) BasicText(label, Modifier.semantics { heading() }, style = type.body.copy(fontWeight = Tokens.weightStrong, color = Tokens.cText2, lineHeight = Tokens.leadingTight.em))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Up to the reward size, but small enough that the 6 letters stay on one line in a narrow box (UB-14).
            val fit = with(LocalDensity.current) { (maxWidth * 0.13f).toSp() }
            BasicText(
                code,
                style = type.display.copy(
                    fontSize = if (fit.value < Tokens.text3xl.value) fit else Tokens.text3xl,
                    lineHeight = Tokens.leadingTight.em, letterSpacing = 0.15.em, fontFeatureSettings = "tnum",
                    color = if (off) Tokens.cText2 else Tokens.cText,
                    textDecoration = if (off) TextDecoration.LineThrough else null,
                ),
            )
        }
        if (state != null) {
            InlineStatus(if (off) R.drawable.ic_lock else R.drawable.ic_lock_open, state, status = if (off) "code-off" else "code-on")
        }
        val copies = copy != null && !off
        if (copies || buttons != null) ActionRow {
            if (copies) Button(copy.orEmpty(), onCopy, icon = R.drawable.ic_copy)
            buttons?.invoke()
        }
    }
}
