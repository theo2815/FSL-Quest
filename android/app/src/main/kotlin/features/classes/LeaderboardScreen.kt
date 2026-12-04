package ph.fslquest.app.features.classes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.SubNav
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** One student on the board (FR-105): first name and last initial only ("Maria S."), never the full name; class
 *  points from class work only (FR-56); [you] is the student who is looking. */
data class BoardRow(val name: String, val points: Int, val you: Boolean = false)

/** @param className as typed (FR-20). @param board highest first: the rank is the row's place. Empty: no points yet. */
data class LeaderboardState(val className: String, val board: List<BoardRow>)

/** The student's own row says how many points take them one place up (FR-105). No other row says anything, and nothing
 *  on the top row or on a tie. */
fun Text.reachLine(board: List<BoardRow>, i: Int): String? {
    val gap = if (i > 0) board[i - 1].points - board[i].points else 0
    if (!board[i].you || gap <= 0) return null
    return if (gap == 1) t(TextKeys.s59_reach_one, Slots.rank to i) else t(TextKeys.s59_reach, Slots.n to gap, Slots.rank to i)
}

/** A row's points; one point in the singular (AF-45c). */
fun Text.pointsText(n: Int): String = if (n == 1) t(TextKeys.s59_points_one) else t(TextKeys.s59_points, Slots.n to n)

/**
 * SCR-59 Class leaderboard (F-29; FR-105 to FR-107), the twin of the website's LeaderboardScreen: first name and last
 * initial, class points, seen only by the class and its teacher. The rank is the list's own number, never a colour.
 * Only the student's own row says how far the next place is; no row is marked for its place (AF-39). No character, not
 * even when empty. The board row is drawn on this screen only, so it stays here, made of `:ui` pieces: the rank beside
 * a ListRow. "You" is said in words with an icon (the website also thickens that row's edge; a feature draws no edge).
 */
@Composable
fun LeaderboardScreen(
    state: LeaderboardState,
    text: Text,
    onBack: () -> Unit,
    onWork: () -> Unit,
    onResults: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    AppFrame(
        top = { TopBar(state.className, exit = Exit(false, text.t(TextKeys.btn_back), onBack)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
    ) {
        SubNav(text.t(TextKeys.s53_sections), text.sections(Section.BOARD, true) { if (it == Section.WORK) onWork() else onResults() }) {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space4)) {
                if (state.board.isEmpty()) {
                    EmptyState(text.t(TextKeys.s59b_title), R.drawable.ic_trophy, text.t(TextKeys.s59b_ins))
                } else {
                    InlineStatus(R.drawable.ic_users, text.t(TextKeys.s59_who))
                    Instruction(R.drawable.ic_star, text.t(TextKeys.s59_ins))
                    Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                        state.board.forEachIndexed { i, row -> Place(i + 1, row, text.reachLine(state.board, i), text) }
                    }
                }
            }
        }
    }
}

/** One place: the rank, then the name, the points, the next place on the student's own row, and "You". TalkBack reads
 *  the place as one item. */
@Composable
private fun Place(rank: Int, row: BoardRow, reach: String?, text: Text) = Row(
    Modifier.semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(Tokens.space3),
    Alignment.CenterVertically,
) {
    BasicText(
        "$rank",
        Modifier.widthIn(min = Tokens.space6),
        style = LocalType.current.display.copy(fontSize = Tokens.textXl, lineHeight = Tokens.leadingTight.em, textAlign = TextAlign.Center),
    )
    ListRow(
        row.name,
        text = text.pointsText(row.points),
        notes = listOfNotNull(reach),
        status = if (row.you) Mark(R.drawable.ic_user, text.t(TextKeys.s59_you)) else null,
    )
}
