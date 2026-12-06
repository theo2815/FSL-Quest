package ph.fslquest.core

import kotlinx.serialization.Serializable
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.Status

// The next step to offer (F-067, F-183; FR-24), the website's core/nextStep.ts. Examples: shared/rules/next-step.json.

@Serializable
data class StepFacts(val id: String, val status: Status, val started: Boolean)

@Serializable
data class NextStepResult(val id: String, val started: Boolean)

data class NextStep(val id: String, val card: CardId, val kind: StopKind, val started: Boolean)

/** The first step that is open and not done, with its saved-run fact; null when there is none. */
fun nextStepOf(steps: List<StepFacts>): NextStepResult? =
    steps.firstOrNull { it.status != Status.LOCKED && it.status != Status.COMPLETED && it.status != Status.MASTERED }
        ?.let { NextStepResult(it.id, it.started) }

/** The first open stop not completed, in card order with Alphabet first; null when every Final Quest is passed.
 *  [cards] narrows the search, as a quest map does for its own card. */
fun nextStep(
    best: Map<String, Best>,
    c: Content,
    camera: Set<SignId>,
    n: Numbers,
    runs: Set<String>,
    cards: List<CardId> = CARDS,
): NextStep? {
    val stops = cards.flatMap { card -> cardStops(c, card).map { card to it } }
    val next = nextStepOf(stops.map { (_, s) -> StepFacts(s.id, stopStatus(s.id, best, c, camera, n, runs), s.id in runs) }) ?: return null
    val (card, stop) = stops.first { it.second.id == next.id }
    return NextStep(stop.id, card, stop.kind, next.started)
}
