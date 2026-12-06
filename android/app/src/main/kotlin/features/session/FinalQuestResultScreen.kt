package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Badge
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.RewardBurst
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.Tokens

/**
 * @param passed passed at 80% of the items (FR-37), worked out before this screen.
 * @param items the items passed, of all of them. A skipped camera item counts as not passed (FR-38).
 * @param need how many must pass, said when it was not passed.
 * @param skipped the skipped camera items, said when it was not passed; null, none.
 * @param points the points this run added (FR-55, FR-56); null, none.
 * @param badges the badges this run earned, in ready words (FR-58, F-022): two may come at once.
 * @param guest a guest: the certificate needs an account, said in place of the certificate line (FR-63).
 */
data class FinalQuestResultState(
    val header: Header,
    val passed: Boolean,
    val items: Count,
    val need: Int,
    val skipped: Int? = null,
    val points: Int? = null,
    val badges: List<BadgeLine> = emptyList(),
    val guest: Boolean = false,
)

/**
 * SCR-31 Final Quest result (F-16; FR-31, FR-37, FR-38, FR-52, FR-55, FR-56, FR-58, FR-60, NFR-23), the twin of the
 * website's FinalQuestResultScreen: passed, with the burst (still under reduced motion), the points, a new badge and the
 * certificate ([onCertificate]: SCR-32, or SCR-33 for a guest); or not passed, counted in items with what is needed
 * and the skips that counted, in the warm colour, never a scolding word. Never a percent.
 */
@Composable
fun FinalQuestResultScreen(
    state: FinalQuestResultState,
    text: Text,
    onClose: () -> Unit,
    onCertificate: () -> Unit,
    onTryAgain: () -> Unit,
    onReview: () -> Unit,
    onMap: () -> Unit,
) {
    val items = arrayOf(Slots.n to state.items.n, Slots.total to state.items.total)
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        CardScreen(mascot = {
            if (state.passed) Mascot(use = BaoUse.quest_passed, line = text.t(TextKeys.s31a_bubble))
            else Mascot(pose = BaoPose.almost, line = text.t(TextKeys.s31b_bubble))
        }) {
            if (state.passed) {
                RewardBurst(text.t(TextKeys.s21_word), line = text.t(TextKeys.s31a_line, *items), icon = R.drawable.ic_trophy)
                for (b in state.badges) Badge(earned = true, name = b.name, rule = b.rule, state = text.t(TextKeys.badge_earned))
                Facts(
                    listOfNotNull(
                        state.points?.let { Fact(R.drawable.ic_sparkles, text.t(TextKeys.s15b_points, Slots.points to it)) },
                        Fact(R.drawable.ic_graduation_cap, text.t(if (state.guest) TextKeys.s33_need else TextKeys.s31a_cert)),
                    ),
                    big = true,
                )
                Instruction(R.drawable.ic_award, text.t(TextKeys.s31a_ins))
                ActionRow { Button(text.t(TextKeys.s31a_see), onCertificate, kind = ButtonKind.GO, icon = R.drawable.ic_graduation_cap) }
            } else {
                Heading(text.t(TextKeys.s31b_title), Tokens.text3xl)
                InlineStatus(R.drawable.ic_rotate_ccw, text.t(TextKeys.s31b_status), tone = Tone.MISS)
                Facts(
                    listOfNotNull(
                        Fact(R.drawable.ic_list_checks, text.t(TextKeys.s31b_count, *items, Slots.need to state.need)),
                        state.skipped?.let { Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s31b_skipped, Slots.n to it)) },
                        Fact(R.drawable.ic_star, text.t(TextKeys.s31b_best)),
                    ),
                    big = true,
                )
                Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s31b_ins))
                // Each button from its own words, so "Review my mistakes" stays on one line.
                ActionRow(fit = true) {
                    Button(text.t(TextKeys.btn_tryagain), onTryAgain, kind = ButtonKind.GO, icon = R.drawable.ic_refresh_cw)
                    Button(text.t(TextKeys.s31b_review), onReview, kind = ButtonKind.SECOND, icon = R.drawable.ic_book_open)
                    Button(text.t(TextKeys.s28c_map), onMap, kind = ButtonKind.SECOND, icon = R.drawable.ic_map)
                }
            }
        }
    }
}
