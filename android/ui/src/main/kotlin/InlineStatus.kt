package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** A state's colour: plain, right, miss (warm, never alarm red), locked or offline. */
enum class Tone(val color: Color) {
    PLAIN(Tokens.cText2), RIGHT(Tokens.cRight), MISS(Tokens.cMiss), LOCKED(Tokens.cText2), OFFLINE(Tokens.cOffline);

    val mark get() = name.lowercase()
}

/**
 * A state said in a line: an icon and short words, so it reads without colour (NFR-26).
 * @param status the state's name for the checks (`status=<name>`), such as "needs-internet". Defaults to the tone.
 * @param quiet body weight, for a lesser state beside a more urgent bold one.
 */
@Composable
fun InlineStatus(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.PLAIN,
    status: String? = null,
    quiet: Boolean = false,
) {
    // "The signs are always FSL" is a product promise, not a muted state: ink, not grey (as the website's Group).
    val color = if (status == "fsl") Tokens.cText else tone.color
    val style = LocalType.current.body.copy(color = color, fontWeight = if (quiet) Tokens.weightBody else Tokens.weightStrong)
    Row(modifier.testTag("status=${status ?: tone.mark}").semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2)) {
        Icon(icon, Modifier.padding(top = 2.dp).size(em(Tokens.textMd)), color)
        BasicText(text, style = style)
    }
}
