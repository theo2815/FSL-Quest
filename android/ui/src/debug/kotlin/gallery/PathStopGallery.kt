package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Island
import ph.fslquest.ui.PathStop
import ph.fslquest.ui.StopStatus

/**
 * Gallery entry of PathStop: the 5 marks of FR-24; your next stop; locked, saying what opens it; the Challenge with
 * "needs internet once"; the Final Quest; hover, focus, pressed. Each open stop has its own words, so none sound the same.
 */
@Composable
fun PathStopGallery(t: Lines) = States {
    Cell("not started, your next stop") { PathStop(StopStatus.NOT_STARTED, t("mark.notstarted"), t("s10.l1"), {}, next = t("mark.next")) }
    Cell("locked: says what opens it") { PathStop(StopStatus.LOCKED, t("mark.locked"), t("s10.l2"), {}, opens = t("s10.opens.l1")) }
    Cell("in progress") { PathStop(StopStatus.IN_PROGRESS, t("mark.inprogress"), t("s10.l2"), {}, island = Island.TWO) }
    Cell("completed") { PathStop(StopStatus.COMPLETED, t("mark.completed"), t("s10.l1"), {}) }
    Cell("mastered") { PathStop(StopStatus.MASTERED, t("mark.mastered"), t("s10.l3"), {}) }
    Cell("Challenge, needs internet once") {
        PathStop(StopStatus.NOT_STARTED, t("mark.notstarted"), t("s10.challenge"), {}, needsInternet = t("s10.need"), island = Island.THREE)
    }
    Cell("Final Quest, locked") { PathStop(StopStatus.LOCKED, t("mark.locked"), t("s10.final"), {}, opens = t("s10.opens.all")) }
    Cell("hover") { PathStop(StopStatus.IN_PROGRESS, t("mark.inprogress"), t("s10.l1"), {}, island = Island.FOUR, interactionSource = still("hover")) }
    Cell("focus") { PathStop(StopStatus.IN_PROGRESS, t("mark.inprogress"), t("s10.l3"), {}, island = Island.TWO, interactionSource = still("focus")) }
    Cell("pressed") { PathStop(StopStatus.COMPLETED, t("mark.completed"), t("s10.l2"), {}, interactionSource = still("pressed")) }
}
