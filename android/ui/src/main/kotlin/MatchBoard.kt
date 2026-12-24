package ph.fslquest.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens

/** One sign or meaning of a Match board. [text] names a sign's small signer box ("Sign 1"), or is the meaning's words;
 *  [photo]: a sign's box is a photo, false a video; [photoPath]: the photo's asset. */
data class MatchItem(
    val text: String,
    val state: OptionState = OptionState.REST,
    val mark: String? = null,
    val chosen: Boolean = false,
    val photo: Boolean = true,
    val photoPath: String? = null,
)

enum class MatchSide { SIGN, MEANING }

/**
 * Quick Quiz: Match (design-system.md § Part B; FR-28), the twin of web/src/lib/ui/MatchBoard.svelte. Signs on the
 * left, meanings on the right, two columns at every width; the rows line up across the columns. Tap a sign, then its
 * meaning: the first tap stays chosen.
 */
@Composable
fun MatchBoard(signs: List<MatchItem>, meanings: List<MatchItem>, onPick: (side: MatchSide, index: Int) -> Unit, modifier: Modifier = Modifier) {
    // On a tablet or laptop a cell stays near the size of its tile.
    Column(modifier.widthIn(max = 640.dp).fillMaxWidth(), Arrangement.spacedBy(Tokens.space3)) {
        for (i in 0 until maxOf(signs.size, meanings.size)) {
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Tokens.space3)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { signs.getOrNull(i)?.let { Cell(it, sign = true) { onPick(MatchSide.SIGN, i) } } }
                Box(Modifier.weight(1f).fillMaxHeight()) { meanings.getOrNull(i)?.let { Cell(it, sign = false) { onPick(MatchSide.MEANING, i) } } }
            }
        }
    }
}

/** A cell: a sign is its small box (up to 192 dp, so a hand shape can be seen; OS-4) with its mark under it. Two mark
 *  lines are kept free ("Hindi magkapareha"), so the rows never grow. */
@Composable
private fun Cell(item: MatchItem, sign: Boolean, onPick: () -> Unit) = Option(
    onPick, Modifier.fillMaxHeight(), label = if (sign) null else item.text, letter = null, state = item.state, mark = item.mark,
    chosen = item.chosen, interactionSource = null,
    content = if (sign) ({ SignerBox(item.text, kind = if (item.photo) SignerKind.PHOTO else SignerKind.VIDEO, small = true, photoPath = item.photoPath) }) else null,
    markLines = 2, compact = true,
)
