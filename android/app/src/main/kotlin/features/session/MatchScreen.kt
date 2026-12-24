package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.MatchBoard
import ph.fslquest.ui.MatchSide
import ph.fslquest.ui.OptionState
import ph.fslquest.ui.ProgressBar
import ph.fslquest.ui.R
import ph.fslquest.ui.MatchItem as BoardItem

/** A right pair, or a pair that is not one. */
enum class PairMark(val state: OptionState, val words: TextKey) {
    RIGHT(OptionState.RIGHT, TextKeys.mark_right), MISS(OptionState.MISS, TextKeys.mark_notpair),
}

/** A sign (it names its small signer box, "Sign 1") or a meaning; [chosen]: the first tap of a pair, waiting for the second.
 *  [photo]: a sign is a photo, false a video (FR-27); [photoPath]: the photo's asset. */
data class MatchItem(
    val label: String,
    val mark: PairMark? = null,
    val chosen: Boolean = false,
    val photo: Boolean = true,
    val photoPath: String? = null,
)

/** @param count which question of the quiz's 5 (FR-128). */
data class MatchState(val header: Header, val count: Count, val signs: List<MatchItem>, val meanings: List<MatchItem>)

/**
 * SCR-14 Quick Quiz: Match (F-11; FR-28, FR-29, FR-128), the twin of the website's MatchScreen: signs on the left,
 * meanings on the right, two columns at every width. A right pair and a pair that is not one each show an icon and
 * words at once. [onPick]: tap a sign, then its meaning. [onNext] shows once every sign and meaning has its mark.
 */
@Composable
fun MatchScreen(state: MatchState, text: Text, onClose: () -> Unit, onPick: (side: MatchSide, index: Int) -> Unit, onNext: () -> Unit) {
    val item = { i: MatchItem ->
        BoardItem(
            i.label, i.mark?.state ?: OptionState.REST,
            i.mark?.let { text.t(it.words) } ?: if (i.chosen) text.t(TextKeys.mark_chosen) else null, i.chosen, i.photo, i.photoPath,
        )
    }
    // Every pair settled: the question is answered, so Next shows (audit L578).
    val settled = (state.signs + state.meanings).all { it.mark != null }
    AppFrame(
        top = { SessionTop(state.header, text, onClose) },
        bar = if (!settled) null else ({
            ActionRow(sticky = true) { Button(text.t(TextKeys.btn_next), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right) }
        }),
    ) {
        FocusScreen(head = { ProgressBar(state.count.n, state.count.total, text.count(state.header, TextKeys.s13_count, state.count)) }) {
            Instruction(R.drawable.ic_list_checks, text.t(TextKeys.s14_ins))
            MatchBoard(state.signs.map(item), state.meanings.map(item), onPick)
            if (settled) Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s13_ins_next))
        }
    }
}
