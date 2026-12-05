package ph.fslquest.core.rules

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Status {
    @SerialName("locked") LOCKED,
    @SerialName("not-started") NOT_STARTED,
    @SerialName("in-progress") IN_PROGRESS,
    @SerialName("completed") COMPLETED,
    @SerialName("mastered") MASTERED,
}

/** What lessonStatus reads. cameraSigns is how many of the lesson's signs are on the build's camera list; locked comes from the unlock rule. */
@Serializable
data class LessonFacts(
    val locked: Boolean,
    val started: Boolean,
    val quizPassed: Boolean,
    val signCheckPassed: Boolean,
    val completed: Boolean,
    val cameraSigns: Int,
)

/** FR-32, FR-48: the status a lesson shows. Mastered is worked out here, never stored. */
fun lessonStatus(i: LessonFacts): Status = when {
    i.locked -> Status.LOCKED
    i.completed && i.quizPassed && (i.signCheckPassed || i.cameraSigns == 0) -> Status.MASTERED
    i.completed -> Status.COMPLETED
    i.started -> Status.IN_PROGRESS
    else -> Status.NOT_STARTED
}
