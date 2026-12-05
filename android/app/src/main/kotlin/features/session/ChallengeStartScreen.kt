package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

/** @param items how many items: 8 to 10 (FR-128). */
data class ChallengeStartState(val header: Header, val items: Int)

/**
 * SCR-26 Challenge start (F-15; FR-34, FR-35, FR-128), the twin of the website's ChallengeStartScreen: what the
 * Challenge holds, said before it starts: the items, a harder mix, signs in a row each checked on its own, 3 tries,
 * "Skip for now" on every camera item, and what makes it Mastered. With no camera step (FR-48) it names quiz questions
 * only, and no row, tries, skip or Mastered line. [onStart] opens the first item.
 */
@Composable
fun ChallengeStartScreen(state: ChallengeStartState, text: Text, onClose: () -> Unit, onStart: () -> Unit) {
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = { Mascot(use = BaoUse.quest_ready, line = text.t(TextKeys.s26_bubble)) }) {
            Heading(text.t(TextKeys.s26_title), Tokens.text3xl)
            val noCamera = state.header.noCamera
            Facts(
                listOf(
                    Fact(R.drawable.ic_list_checks, text.t(if (noCamera) TextKeys.s26b_items else TextKeys.s26_items, Slots.n to state.items)),
                    Fact(R.drawable.ic_flame, text.t(TextKeys.s26_mix)),
                ) + if (noCamera) emptyList() else listOf(
                    Fact(R.drawable.ic_camera, text.t(TextKeys.s26_row)),
                    Fact(R.drawable.ic_refresh_cw, text.t(TextKeys.s26_tries)),
                    Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s26_skip)),
                    Fact(R.drawable.ic_star, text.t(TextKeys.s26_mastered)),
                ),
            )
            Instruction(R.drawable.ic_play, text.t(TextKeys.s26_ins))
            ActionRow { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) }
        }
    }
}
