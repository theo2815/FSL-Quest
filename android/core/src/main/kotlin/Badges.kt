package ph.fslquest.core

import kotlinx.serialization.Serializable
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus

// The badges earned (F-022, F-183; FR-58), the website's core/badges.ts. Worked out from the stored rows; an earned one
// is written once by the ViewModel. Examples: shared/rules/badges.json.

/** What the stored best row never holds: the stop's kind, and how many of its signs are on the camera list. */
@Serializable
data class BadgeInfo(val kind: StopKind, val cameraSigns: Int)

/** The badge IDs (FR-58), as stored and as the examples name them. */
object Badges {
    const val FIRST = "first"
    const val ALPHA = "alpha"
    const val PERFECT = "perfect"
    const val CAMERA = "camera"
    const val HEALTH = "health"
    const val QUEST = "quest"
}

data class BadgeFacts(val best: Map<String, Best>, val info: Map<String, BadgeInfo>, val notes: List<SignNote>, val finalsPassed: List<CardId>)

/** Every badge earned, each once, in the order first, alpha, perfect, camera, health, quest: two may come at once. */
fun earnedBadges(i: BadgeFacts, n: Numbers): List<String> {
    val firstTry = i.notes.filter { it.firstTryPass }.map { it.sign }.toSet()
    val finals = i.finalsPassed.toSet()
    val perfect = i.best.any { (id, b) ->
        val info = i.info[id]
        info?.kind == StopKind.LESSON && b.stars == 3 &&
            lessonStatus(LessonFacts(false, true, b.quizPassed, b.signCheckPassed, b.completed, info.cameraSigns)) == Status.MASTERED
    }
    return listOf(
        Badges.FIRST to (i.best.values.any { it.signCheckPassed } || firstTry.isNotEmpty()),
        Badges.ALPHA to (CardId("alphabet") in finals),
        Badges.PERFECT to perfect,
        Badges.CAMERA to (firstTry.size >= n.badges.cameraProSigns),
        Badges.HEALTH to (CardId("health") in finals),
        Badges.QUEST to CARDS.all { it in finals },
    ).filter { it.second }.map { it.first }
}
