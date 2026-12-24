package ph.fslquest.core.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ph.fslquest.core.SignId

@Serializable
enum class Phase {
    @SerialName("learn") LEARN,
    @SerialName("quiz") QUIZ,
    @SerialName("result") RESULT,
    @SerialName("camera") CAMERA,
    @SerialName("done") DONE,
}

/** What a run added, kept from its first quiz result on so a run closed before the best merge can rebuild its summary (F-188). */
@Serializable
data class RunOutcome(val stars: Int, val pointsAdded: Int, val again: Boolean, val passed: Boolean)

/**
 * sign: which sign of a camera item this right answer passed (S3 audit answer 2). notPassed: a Final Quest camera item
 * that used all its tries (FR-44); it is not a skip.
 */
@Serializable
data class AnswerMark(val step: Int, val right: Boolean, val skipped: Boolean = false, val sign: SignId? = null, val notPassed: Boolean = false)

/** One run, saved after every step (NFR-40). matched: right pairs so far on the Match board on screen. result: the quiz result. */
@Serializable
data class RunState(
    val v: Int,
    val index: Int,
    val phase: Phase,
    val answers: List<AnswerMark>,
    val tries: Int,
    val matched: Int,
    val savedAt: String,
    val result: RunOutcome? = null,
)

/** What the device keeps of a run: the plan as built, so a resume shows the same questions, and the run state. */
@Serializable
data class SavedRun(val plan: Plan, val state: RunState)
