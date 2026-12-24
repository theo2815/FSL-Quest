package ph.fslquest.app.features.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import ph.fslquest.core.LessonId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.Stars
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
enum class Backup(val chip: ChipStatus, val words: TextKey) {
    ON_PHONE(ChipStatus.ON_PHONE, TextKeys.chip_onphone),
    BACKED_UP(ChipStatus.BACKED_UP, TextKeys.chip_backedup),
    WAITING(ChipStatus.WAITING, TextKeys.chip_waiting),
}

/** An open lesson to replay, with its stars, 1 to 3 (FR-66, FR-57); null: not played yet (F-023). A locked lesson is never here. */
data class Replay(val id: LessonId, val name: String, val stars: Int?)

/** A lesson whose Sign Check can be done later (FR-134). */
data class SignCheckItem(val id: LessonId, val name: String)

/**
 * @param mistakes how many signs the user missed lately (FR-67). 0: an empty state instead of "Review my mistakes".
 * @param lessons the open lessons, in order, played or not.
 * @param someLocked some lessons are still locked: a line says they show here once they open.
 * @param offline shows the offline chip (SCR-40, FR-125).
 * @param signCheck the lessons whose Sign Check can be done later; none: no heading and no row.
 */
data class PracticeState(
    val backup: Backup,
    val mistakes: Int,
    val lessons: List<Replay>,
    val someLocked: Boolean,
    val offline: Boolean = false,
    val signCheck: List<SignCheckItem> = emptyList(),
)

/**
 * SCR-36 Practice (F-21; FR-66 to FR-69), the twin of the website's PracticeScreen: "Review my mistakes", shuffle, and
 * replay of an open lesson ([onReplay] with its lesson ID). Practice gives no points and never lowers the stars.
 * No mistakes yet: an empty state comes after shuffle, so shuffle stays on the first screen. An open lesson not played yet
 * shows "Not played yet" in place of its stars (F-023, NFR-26).
 */
@Composable
fun PracticeScreen(
    state: PracticeState,
    text: Text,
    onReview: () -> Unit,
    onShuffle: () -> Unit,
    onReplay: (id: LessonId) -> Unit,
    onSignCheckLater: (id: LessonId) -> Unit,
    onHome: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    val chips = (if (state.offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList()) +
        (state.backup.chip to text.t(state.backup.words))
    val type = LocalType.current
    val sub = type.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, lineHeight = Tokens.leadingTight.em)
    AppFrame(
        top = { TopBar(text.t(TextKeys.nav_practice), chips = chips) },
        nav = {
            NavTabs(text.t(TextKeys.nav_label), listOf(
                NavItem(text.t(TextKeys.nav_home), R.drawable.ic_house, onSelect = onHome),
                NavItem(text.t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, current = true),
                NavItem(text.t(TextKeys.nav_progress), R.drawable.ic_trophy, onSelect = onProgress),
                NavItem(text.t(TextKeys.nav_settings), R.drawable.ic_settings, onSelect = onSettings),
            ))
        },
    ) {
        // Held to a reading width on a wide screen, as Settings is.
        Column(Modifier.widthIn(max = Tokens.bpTablet), Arrangement.spacedBy(Tokens.space4)) {
            InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s36_safe))
            Heading(text.t(TextKeys.s36_title), type.display.copy(fontSize = Tokens.text2xl, lineHeight = Tokens.leadingTight.em))
            Instruction(R.drawable.ic_rotate_ccw, text.t(TextKeys.s36_ins))
            if (state.mistakes > 0) {
                ListRow(
                    text.t(TextKeys.s31b_review), icon = R.drawable.ic_book_open,
                    text = text.t(TextKeys.s36_review_text, Slots.n to state.mistakes),
                    notes = listOf(text.t(TextKeys.s36_nopoints)), onOpen = onReview,
                )
            }
            ListRow(
                text.t(TextKeys.s36_shuffle), icon = R.drawable.ic_sparkles, text = text.t(TextKeys.s36_shuffle_text),
                notes = listOf(text.t(TextKeys.s36_nopoints)), onOpen = onShuffle,
            )
            if (state.signCheck.isNotEmpty()) {
                Heading(text.t(TextKeys.s36_later), sub)
                for (l in state.signCheck) key("later-${l.id.v}") {
                    ListRow(l.name, icon = R.drawable.ic_camera, text = text.t(TextKeys.s36_later_text), onOpen = { onSignCheckLater(l.id) })
                }
            }
            if (state.mistakes == 0) {
                // Bao beside the empty card, not inside it: the empty-progress body without a second face in the bubble (AF-18).
                Mascot(pose = BaoPose.rest, line = text.t(TextKeys.s36b_bubble))
                EmptyState(text.t(TextKeys.s36b_title), R.drawable.ic_book_open, text.t(TextKeys.s36b_text))
            }
            Heading(text.t(TextKeys.s36_replay), sub)
            for (lesson in state.lessons) key(lesson.id) {
                // The stars inside the row's tap area (AF-32).
                ListRow(lesson.name, onOpen = { onReplay(lesson.id) }, below = {
                    val stars = lesson.stars
                    if (stars != null) Stars(stars, text.t(STARS.getValue(stars)), small = true)
                    else InlineStatus(StopStatus.NOT_STARTED.icon, text.t(TextKeys.s36_new), status = StopStatus.NOT_STARTED.mark)
                })
            }
            if (state.someLocked) InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s36_locked), tone = Tone.LOCKED)
        }
    }
}

private val STARS = mapOf(1 to TextKeys.stars_1, 2 to TextKeys.stars_2, 3 to TextKeys.stars_3)

@Composable
private fun Heading(words: String, style: TextStyle) = BasicText(words, Modifier.semantics { heading() }, style = style)
