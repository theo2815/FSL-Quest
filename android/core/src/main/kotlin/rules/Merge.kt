package ph.fslquest.core.rules

import kotlinx.serialization.Serializable

/** The best result of one lesson, Challenge or Final Quest. passedAt is the ISO time of the first pass, or null. */
@Serializable
data class Best(
    val quiz: Int,
    val stars: Int,
    val points: Int,
    val completed: Boolean,
    val quizPassed: Boolean,
    val signCheckPassed: Boolean,
    val passedAt: String? = null,
)

/** FR-31, FR-56, NFR-39: field by field, so any order and any repeat give the same best. */
fun mergeBest(a: Best, b: Best): Best = Best(
    quiz = maxOf(a.quiz, b.quiz),
    stars = maxOf(a.stars, b.stars),
    points = maxOf(a.points, b.points),
    completed = a.completed || b.completed,
    quizPassed = a.quizPassed || b.quizPassed,
    signCheckPassed = a.signCheckPassed || b.signCheckPassed,
    // shortcut: string order is time order only for UTC instants written alike (this device's Clock); compare
    // as times when rows from another device merge in (FR-123, S5).
    passedAt = when {
        a.passedAt == null -> b.passedAt
        b.passedAt == null || a.passedAt < b.passedAt -> a.passedAt
        else -> b.passedAt
    },
)
