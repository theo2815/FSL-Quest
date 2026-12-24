package ph.fslquest.app.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.core.StopKind
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Island
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.PathStop
import ph.fslquest.ui.R
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * A step of the course: a lesson, a Challenge or the Final Quest (FR-24, FR-25).
 * @param id the content ID of the lesson, the Challenge or the Final Quest; [onOpenStop][QuestMapScreen] hands it out.
 * @param kind from the content, never from the name (F-021).
 * @param next your next stop. @param opens on a locked stop: what opens it.
 * @param needsInternet not on this phone yet: "Needs internet once".
 * @param signCheck a lesson whose Sign Check can be done later: a row under the path opens it (FR-134).
 */
data class Stop(
    val id: String,
    val name: String,
    val kind: StopKind,
    val status: StopStatus,
    val next: Boolean = false,
    val opens: String? = null,
    val needsInternet: Boolean = false,
    val signCheck: Boolean = false,
)

/** @param firstVisit shows the character beside the next step. @param stops in order. */
data class QuestMapState(
    val course: CourseId,
    val firstVisit: Boolean,
    val backup: Backup,
    val next: Next?,
    val stops: List<Stop>,
    val offline: Boolean = false,
)

/**
 * SCR-10 Quest map (F-09; FR-24, FR-25, FR-125, FR-126), the twin of the website's QuestMapScreen: the course's steps
 * as one path in lesson order, each with one of the 5 marks in an icon and words; a locked stop says what opens it. On
 * the first visit Bao stands beside your next stop. Android keeps the disc stops, and so has no "Pause motion", until
 * its island map (owner, 2026-12-04: the motion states wait for it).
 */
@Composable
fun QuestMapScreen(
    state: QuestMapState,
    text: Text,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onOpenStop: (id: String) -> Unit,
    onSignCheckLater: (id: String) -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
) {
    AppFrame(
        top = { TopBar(text.t(state.course.title), exit = Exit(close = false, text.t(TextKeys.btn_back), onBack), chips = text.chips(state.offline, state.backup)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
        side = {
            NextCard(state.next, text, onNext, TextKeys.s10c_ins)
            if (state.backup == Backup.WAITING) InlineStatus(R.drawable.ic_refresh_cw, text.t(TextKeys.s10_waiting), status = ChipStatus.WAITING.mark)
        },
    ) {
        // No instruction line: the Next step card and the "Next" tag already say where to go (AF-26). One path, centred.
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space5), Alignment.CenterHorizontally) {
            for (stop in state.stops) {
                PathStop(
                    stop.status,
                    text.mark(stop.status).text,
                    stop.name,
                    { onOpenStop(stop.id) },
                    opens = stop.opens,
                    next = if (stop.next) text.t(TextKeys.mark_next) else null,
                    needsInternet = if (stop.needsInternet) text.t(TextKeys.s10_need) else null,
                    island = Island.entries[state.course.ordinal],
                )
                if (stop.next && state.firstVisit) Mascot(use = BaoUse.next_step, line = text.t(TextKeys.s10_bubble), small = true)
            }
        }
        val later = state.stops.filter { it.signCheck }
        if (later.isNotEmpty()) Column(Modifier.widthIn(max = Tokens.bpTablet), Arrangement.spacedBy(Tokens.space4)) {
            BasicText(
                text.t(TextKeys.s10_later), Modifier.semantics { heading() },
                style = LocalType.current.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, lineHeight = Tokens.leadingTight.em),
            )
            for (stop in later) key("later-${stop.id}") {
                ListRow(stop.name, icon = R.drawable.ic_camera, text = text.t(TextKeys.s10_later_text), onOpen = { onSignCheckLater(stop.id) })
            }
        }
    }
}
