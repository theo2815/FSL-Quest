package ph.fslquest.core.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ph.fslquest.core.Numbers

@Serializable
enum class Skip {
    @SerialName("completes") COMPLETES,
    @SerialName("not-passed") NOT_PASSED,
    @SerialName("skipped-camera") SKIPPED_CAMERA,
}

@Serializable
enum class ResultKind {
    @SerialName("none") NONE,
    @SerialName("own") OWN,
    @SerialName("class") CLASS,
    @SerialName("both") BOTH,
}

/** What an activity allows and where its result goes (design § 4). */
@Serializable
data class Policy(
    val tries: Int,
    val demoReplay: Boolean,
    val moreTries: Int,
    val saved: Boolean,
    val skip: Skip,
    val passPercent: Int?,
    val timerSeconds: Int?,
    val result: ResultKind,
)

/** FR-37, FR-38, FR-44, F-187: a lesson and a Challenge 3 tries, a demo replay, 3 more; a Final Quest 3 tries, then not passed. */
fun policyFor(activity: Activity, n: Numbers): Policy {
    val lesson = Policy(
        tries = n.tries.base,
        demoReplay = n.tries.demoReplay,
        moreTries = n.tries.more,
        saved = true,
        skip = Skip.COMPLETES,
        passPercent = n.quizGate,
        timerSeconds = null,
        result = ResultKind.OWN,
    )
    return when (activity) {
        Activity.FINAL -> lesson.copy(demoReplay = false, moreTries = 0, skip = Skip.NOT_PASSED, passPercent = n.finalQuestPass)
        Activity.PRACTICE -> lesson.copy(saved = false, passPercent = null, result = ResultKind.NONE)
        // shortcut: an exam and a redo take the teacher's settings (FR-91 to FR-104); only their skip and result are set, until S4.
        Activity.EXAM, Activity.REDO -> lesson.copy(skip = Skip.SKIPPED_CAMERA, passPercent = null, result = ResultKind.CLASS)
        Activity.LESSON, Activity.CHALLENGE -> lesson
    }
}
