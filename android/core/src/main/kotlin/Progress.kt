package ph.fslquest.core

import kotlinx.serialization.Serializable
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus

// A stop's and a course's status, and how much of a course is done (F-183; FR-24, FR-32, FR-48, FR-65), the website's
// core/progress.ts. Worked out from the stored best rows and saved runs, never stored. Examples: shared/rules/percent.json,
// course-status.json.

private fun Status.done() = this == Status.COMPLETED || this == Status.MASTERED

/** Steps completed or mastered over all steps, in whole percent rounded down; 0 for no steps. */
fun percentOf(steps: List<Status>): Int = if (steps.isEmpty()) 0 else steps.count { it.done() } * 100 / steps.size

/** A course step as courseStatusOf reads it: its status, and whether it has a best row or a saved run. */
@Serializable
data class CourseStep(val status: Status, val started: Boolean)

/** locked when not open; completed when its Final Quest is passed; in progress once a step moved or has a saved run. */
fun courseStatusOf(open: Boolean, steps: List<CourseStep>, finalPassed: Boolean): Status = when {
    !open -> Status.LOCKED
    finalPassed -> Status.COMPLETED
    steps.any { it.started || (it.status != Status.LOCKED && it.status != Status.NOT_STARTED) } -> Status.IN_PROGRESS
    else -> Status.NOT_STARTED
}

/** [runs] holds the stop IDs that have a saved run; a stop is started when it has a best row or a saved run. */
fun stopStatus(stopId: String, best: Map<String, Best>, c: Content, camera: Set<SignId>, n: Numbers, runs: Set<String>): Status {
    val locked = !stopUnlocked(stopId, best, c, n)
    val b = best[stopId]
    val started = b != null || stopId in runs
    val facts = LessonFacts(
        locked = locked,
        started = started,
        quizPassed = b?.quizPassed ?: false,
        signCheckPassed = b?.signCheckPassed ?: false,
        completed = b?.completed ?: false,
        cameraSigns = 0,
    )
    val lesson = c.lessons[LessonId(stopId)]
    if (lesson != null) return lessonStatus(facts.copy(cameraSigns = lesson.signs.count { it in camera }))
    val topic = c.topics.values.find { it.challenge.id.v == stopId }
    if (topic != null) {
        val onCamera = topic.lessons.flatMap { c.lessons[it]?.signs.orEmpty() }.toSet().count { it in camera }
        return challengeStatus(facts.copy(cameraSigns = if (onCamera >= 2) onCamera else 0)) // FR-34: under 2, no camera item
    }
    return when {
        locked -> Status.LOCKED
        b?.completed == true -> Status.COMPLETED
        started -> Status.IN_PROGRESS
        else -> Status.NOT_STARTED
    }
}

/** Stops completed over all stops of the card: lessons, Challenges and the Final Quest, each once (FR-65). */
fun percent(card: CardId, best: Map<String, Best>, c: Content): Int =
    percentOf(cardStops(c, card).map { if (best[it.id]?.completed == true) Status.COMPLETED else Status.NOT_STARTED })

/** Progress's totals: [stars] of every lesson's best row over [starsOf], the most the lessons can have (3 each, starsFor),
 * and the [points] of the best rows only (FR-56, FR-57). A row whose ID the content no longer has is ignored. */
data class Totals(val stars: Int, val starsOf: Int, val points: Int)

fun totals(best: Map<String, Best>, c: Content): Totals {
    val known = CARDS.flatMap { card -> cardStops(c, card).map { it.id } }
    return Totals(c.lessons.keys.sumOf { best[it.v]?.stars ?: 0 }, 3 * c.lessons.size, known.sumOf { best[it]?.points ?: 0 })
}

/** "Completed" on a course means its Final Quest is passed (F-183). */
fun courseStatus(card: CardId, best: Map<String, Best>, c: Content, camera: Set<SignId>, n: Numbers, runs: Set<String>): Status {
    val final = c.cards[card]?.finalQuest?.id?.v
    return courseStatusOf(
        open = cardUnlocked(card, best, c, n),
        steps = cardStops(c, card).map { CourseStep(stopStatus(it.id, best, c, camera, n, runs), it.id in best || it.id in runs) },
        // shortcut: a passed Final Quest is its best row's completed, as unlock, percent and nextStep read it; S2-24's
        // finalQuestPassed decides it for all four
        finalPassed = final != null && best[final]?.completed == true,
    )
}
