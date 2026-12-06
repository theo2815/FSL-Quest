package ph.fslquest.core

import kotlinx.serialization.Serializable
import ph.fslquest.core.rules.Best

// The practice sets (F-183, F-023; FR-66, FR-67, FR-68, FR-69), the website's core/practice.ts. Examples:
// shared/rules/practice-sets.json. Practice never changes a best row: these only pick signs and list lessons.

enum class PracticeKind { MISTAKES, SHUFFLE, LESSON }

/** What the practice sets read from the content: every lesson in card order with its signs, and the unlocked ones. */
data class PracticeInput(val lessons: Map<LessonId, List<SignId>>, val unlocked: List<LessonId>)

fun practiceInput(c: Content, best: Map<String, Best>, n: Numbers): PracticeInput {
    val ids = CARDS.flatMap { cardStops(c, it) }.filter { it.kind == StopKind.LESSON }.map { LessonId(it.id) }
    return PracticeInput(ids.associateWith { c.lessons[it]?.signs.orEmpty() }, ids.filter { stopUnlocked(it.v, best, c, n) })
}

/** MISTAKES: the missed signs (FR-67); SHUFFLE: setSize signs of the unlocked lessons (FR-68); LESSON: an unlocked
 * lesson's signs in order, none for a locked one (FR-66). */
fun practiceSigns(
    kind: PracticeKind,
    lesson: LessonId?,
    lessons: Map<LessonId, List<SignId>>,
    unlocked: List<LessonId>,
    notes: List<SignNote>,
    n: Numbers,
    rng: Rng,
): List<SignId> = when (kind) {
    PracticeKind.MISTAKES -> mistakeSet(notes, n)
    PracticeKind.LESSON -> if (lesson != null && lesson in unlocked) lessons[lesson].orEmpty() else emptyList()
    PracticeKind.SHUFFLE -> {
        val pool = lessons.filterKeys { it in unlocked }.values.flatten().distinct().toMutableList()
        buildList { while (size < n.practice.setSize && pool.isNotEmpty()) add(pool.removeAt(rng.int(pool.size))) }
    }
}

/** An open lesson on Practice: [stars] of its best row, null when it has none (not played yet). */
@Serializable
data class PracticeLesson(val id: LessonId, val stars: Int?)

/** Every unlocked lesson, in lessons order, played or not, with the stars of its best row (null with none). */
fun practiceLessons(lessons: Map<LessonId, List<SignId>>, unlocked: List<LessonId>, best: Map<String, Best>): List<PracticeLesson> =
    lessons.keys.filter { it in unlocked }.map { id -> PracticeLesson(id, best[id.v]?.stars?.takeIf { it in 1..3 }) }
