package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Crossing
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Stars
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.Tokens

/**
 * @param lesson the lesson's number, as in "Lesson 1 done!".
 * @param again a replay, or after a skip: nothing new. The stars shown are the best ones, which stay (FR-31, FR-57).
 * @param mastered Sign Check was passed (FR-32).
 * @param stars 1 to 3.
 * @param points the points this run added; null, none (points count the best run, FR-56).
 * @param badges the badges this run earned, in ready words (FR-58, F-022).
 * @param cardsOpened the names of the course cards this run opened (FR-59, F-061).
 * @param next the next lesson's name, and [opened] whether this run opened it or it was open already (FR-59).
 * @param island the next lesson's island, when this new completion opened it: Bao hops, crosses there and welcomes the
 *   learner (CH-11G, as the website's). Null: no next island, the ordinary result. Never with [again].
 */
data class LessonSummaryState(
    val header: Header,
    val lesson: Int,
    val stars: Int,
    val next: String,
    val again: Boolean = false,
    val mastered: Boolean = false,
    val points: Int? = null,
    val badges: List<BadgeLine> = emptyList(),
    val cardsOpened: List<String> = emptyList(),
    val opened: Boolean = false,
    val island: NextIsland? = null,
)

/**
 * The next lesson's island on the lesson summary: its number and topic (from the lesson data). [arrived]: the crossing
 * already played for this completion, so a revisit shows Bao there without moving.
 */
data class NextIsland(val n: Int, val topic: String, val arrived: Boolean = false)

/**
 * SCR-24 Lesson summary (F-17; FR-55 to FR-59), the twin of the website's LessonSummaryScreen: the stars, the points, a
 * new badge and what opened, on one screen. A replay, or a run after a skip, says plainly that nothing new came: the
 * best stars stay and no points are added, and the character does not celebrate. [onContinue] goes back to the quest
 * map; [onSeeBadge] opens the new badge sheet. A lesson with no camera step says so on its Mastered line, since no Sign
 * Check was passed (FR-48).
 */
@Composable
fun LessonSummaryScreen(state: LessonSummaryState, text: Text, onClose: () -> Unit, onContinue: () -> Unit, onSeeBadge: () -> Unit) {
    val n = Slots.n to state.lesson
    val stars = text.t(listOf(TextKeys.stars_1, TextKeys.stars_2, TextKeys.stars_3)[state.stars - 1])
    val lesson = Slots.lesson to state.next
    AppFrame(top = { SessionTop(state.header, text, onClose) }) {
        // The welcome on the next lesson's island, in the text language.
        val crossing = state.island?.let {
            val island = text.t(TextKeys.bao_lesson_island, Slots.n to it.n)
            Crossing(text.t(TextKeys.bao_lesson_arrival, Slots.island to island, Slots.topic to it.topic), text.t(TextKeys.bao_lesson_skip), it.arrived)
        }
        val mascot: (@Composable () -> Unit)? = when {
            state.again -> null // a replay or a run after a skip: nothing new, so no celebration
            crossing != null -> { { Mascot(use = BaoUse.lesson_completed, line = text.t(TextKeys.bao_lesson_completed), crossing = crossing) } }
            else -> { { Mascot(pose = BaoPose.hooray, line = text.t(TextKeys.s24_bubble)) } }
        }
        CardScreen(mascot = mascot) {
            Heading(text.t(if (state.again) TextKeys.s24b_title else TextKeys.s24_title, n), Tokens.text3xl)
            if (state.mastered) InlineStatus(R.drawable.ic_star, text.t(if (state.header.noCamera) TextKeys.s24c_mastered else TextKeys.s24_mastered), tone = Tone.RIGHT)
            Stars(state.stars, if (state.again) text.t(TextKeys.s24b_best, Slots.stars to stars) else stars)
            Facts(
                listOfNotNull(
                    Fact(R.drawable.ic_sparkles, if (state.points != null) text.t(TextKeys.s15b_points, Slots.points to state.points) else text.t(TextKeys.s24b_points)),
                    Fact(
                        R.drawable.ic_award,
                        if (state.badges.isNotEmpty()) text.t(TextKeys.s24_badge, Slots.badge to state.badges.joinToString(", ") { it.name }) else text.t(TextKeys.s24b_nobadge),
                    ),
                    Fact(R.drawable.ic_lock_open, text.t(if (state.opened) TextKeys.s24_opened else TextKeys.s24b_noopen, lesson)),
                    if (state.cardsOpened.isEmpty()) null else Fact(R.drawable.ic_lock_open, text.t(TextKeys.s24_cards, Slots.cards to state.cardsOpened.joinToString(", "))),
                ),
                big = true,
            )
            Instruction(R.drawable.ic_map, text.t(TextKeys.s24_ins))
            ActionRow {
                Button(text.t(TextKeys.btn_continue), onContinue, kind = ButtonKind.GO, icon = R.drawable.ic_arrow_right)
                if (state.badges.isNotEmpty()) Button(text.t(TextKeys.s24_see), onSeeBadge, kind = ButtonKind.SECOND, icon = R.drawable.ic_award)
            }
        }
    }
}
