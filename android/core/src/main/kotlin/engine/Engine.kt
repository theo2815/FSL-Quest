package ph.fslquest.core.engine

import kotlinx.serialization.Serializable
import ph.fslquest.core.Numbers
import ph.fslquest.core.QuizKind
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.PointsFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus
import ph.fslquest.core.rules.pointsFor
import ph.fslquest.core.rules.starsFor

// The session engine (F-008, F-012; FR-26, FR-30, FR-31, FR-48, NFR-39, NFR-40), as shared/rules/engine.json says.
sealed interface RunEvent {
    data object Next : RunEvent
    data object Back : RunEvent
    data class Answer(val right: Boolean) : RunEvent
    data object Skip : RunEvent
}

@Serializable
data class RunResult(val correct: Int, val total: Int, val stars: Int, val passed: Boolean, val points: Int, val status: Status)

private fun Plan.isQuiz(i: Int) = steps.getOrNull(i) is Step.Quiz
private fun RunState.answered(i: Int) = answers.any { it.step == i }

private fun phaseAt(p: Plan, i: Int): Phase = when (p.steps.getOrNull(i)) {
    null -> Phase.DONE
    is Step.Camera -> Phase.CAMERA
    Step.Note, is Step.Sign -> Phase.LEARN
    is Step.Quiz -> Phase.QUIZ
}

/** Moving to a step clears its tries and matched pairs. */
private fun moveTo(p: Plan, s: RunState, index: Int, now: String) = s.copy(index = index, phase = phaseAt(p, index), tries = 0, matched = 0, savedAt = now)

/** FR-30: the quiz alone again, from [index]; the quiz answers are cleared, the others kept. */
private fun quizAgain(p: Plan, s: RunState, index: Int, now: String) = moveTo(p, s, index, now).copy(answers = s.answers.filter { !p.isQuiz(it.step) })

private class Score(val correct: Int, val total: Int, val passes: Boolean)

/** The quiz score as it stands: the right answers of the quiz steps, of all of them. */
private fun score(p: Plan, s: RunState, n: Numbers): Score {
    val total = p.steps.count { it is Step.Quiz }
    val correct = s.answers.count { p.isQuiz(it.step) && it.right }
    val pass = policyFor(p.activity, n).passPercent
    return Score(correct, total, pass != null && correct * 100 >= pass * total) // no pass mark (practice): never passed
}

fun startRun(p: Plan, now: String): RunState = RunState(v = 1, index = 0, phase = phaseAt(p, 0), answers = emptyList(), tries = 0, matched = 0, savedAt = now)

/**
 * A saved run picks up where it was, with the plan it was saved with. A saved state of another version, or one whose
 * step or phase does not fit the plan, starts over: the stored row is outside input.
 */
fun resumeRun(p: Plan, s: RunState, now: String): RunState {
    val fits = s.v == 1 && s.index in 0..p.steps.size &&
        (s.phase == phaseAt(p, s.index) || (s.phase == Phase.RESULT && s.index == p.gateAfter))
    return if (fits) s.copy(savedAt = now) else startRun(p, now)
}

/**
 * One event. An event these rules do not name gives the state back unchanged. next on the gate step is settleQuiz's, as
 * it needs the best row: the holder calls settleQuiz first and advance when that gave the state back unchanged.
 */
fun advance(p: Plan, s: RunState, ev: RunEvent, now: String): RunState {
    val i = s.index
    val step = p.steps.getOrNull(i)
    val failed = s.phase == Phase.RESULT && s.result?.passed != true && p.activity != Activity.FINAL
    val open = (s.phase == Phase.QUIZ || s.phase == Phase.CAMERA) && !s.answered(i)
    val tries = s.tries + 1
    return when (ev) {
        RunEvent.Next -> when {
            s.phase == Phase.LEARN -> moveTo(p, s, i + 1, now)
            s.phase == Phase.RESULT -> if (failed) quizAgain(p, s, p.steps.indexOfFirst { it is Step.Quiz }, now) else moveTo(p, s, (p.gateAfter ?: i) + 1, now)
            (s.phase == Phase.QUIZ || s.phase == Phase.CAMERA) && s.answered(i) && i != p.gateAfter -> moveTo(p, s, i + 1, now)
            else -> s
        }
        RunEvent.Back -> {
            val firstSign = p.steps.indexOfFirst { it is Step.Sign }
            when {
                (s.phase == Phase.LEARN || s.phase == Phase.QUIZ) && i > 0 -> moveTo(p, s, i - 1, now)
                failed && firstSign >= 0 -> quizAgain(p, s, firstSign, now)
                else -> s
            }
        }
        RunEvent.Skip ->
            if (open && step is Step.Camera) moveTo(p, s.copy(answers = s.answers + AnswerMark(i, right = false, skipped = true)), i + 1, now) else s
        is RunEvent.Answer -> when {
            !open -> s
            step is Step.Quiz && step.item.kind == QuizKind.WATCH_PICK -> s.copy(tries = tries, answers = s.answers + AnswerMark(i, ev.right), savedAt = now)
            step is Step.Quiz -> {
                val matched = s.matched + if (ev.right) 1 else 0
                // FR-28: the board is right only when every pair was right the first time (S2 plan answer c).
                val done = if (matched == step.item.options.size) listOf(AnswerMark(i, tries == matched)) else emptyList()
                s.copy(tries = tries, matched = matched, answers = s.answers + done, savedAt = now)
            }
            // shortcut: a wrong camera answer only counts a try; what a run of misses leads to is the tries rule, S2-18.
            else -> s.copy(tries = tries, answers = if (ev.right) s.answers + AnswerMark(i, true) else s.answers, savedAt = now)
        }
    }
}

/**
 * The quiz result, once per pass through the gate: on the answered gate step it stores what the run added (F-188) and
 * goes to the result; in any other state it gives s back unchanged, so a second call changes nothing. A retry keeps the
 * earlier result and the next settle adds to its points, so `before` must be the best as merged after the earlier
 * settle, never the best from before the run. The holder saves this state first, then merges bestOf.
 */
fun settleQuiz(p: Plan, s: RunState, before: Best?, n: Numbers, now: String): RunState {
    if (s.phase != Phase.QUIZ || s.index != p.gateAfter || !s.answered(s.index)) return s
    val settled = s.copy(phase = Phase.RESULT, savedAt = now)
    val row = bestOf(p, settled, n)
    val added = maxOf(0, row.points - (before?.points ?: 0))
    return settled.copy(
        result = RunOutcome(
            stars = row.stars,
            pointsAdded = (s.result?.pointsAdded ?: 0) + added,
            again = s.result?.again ?: (before?.completed ?: false),
            passed = row.quizPassed,
        )
    )
}

/** FR-31, FR-56: the run's own best row at its quiz result; passedAt is the time of the settle. */
fun bestOf(p: Plan, s: RunState, n: Numbers): Best {
    val sc = score(p, s, n)
    return Best(
        quiz = sc.correct,
        stars = starsFor(sc.correct, sc.total, n),
        points = pointsFor(PointsFacts(quizCorrect = sc.correct, cameraItems = 0), n),
        completed = sc.passes && p.steps.none { it is Step.Camera },
        quizPassed = sc.passes,
        signCheckPassed = false,
        passedAt = if (sc.passes) s.savedAt else null,
    )
}

/** FR-32, FR-48, FR-55: what the run shows. passed only once the quiz is settled; camera steps add their points. */
fun runResult(p: Plan, s: RunState, n: Numbers): RunResult {
    val sc = score(p, s, n)
    val passed = sc.passes && (s.phase == Phase.RESULT || s.phase == Phase.CAMERA || s.phase == Phase.DONE)
    val camera = p.steps.withIndex().filter { it.value is Step.Camera }
    fun answer(i: Int) = s.answers.find { it.step == i }
    val cameraRight = camera.count { answer(it.index)?.right == true }
    return RunResult(
        correct = sc.correct,
        total = sc.total,
        stars = starsFor(sc.correct, sc.total, n),
        passed = passed,
        points = pointsFor(PointsFacts(quizCorrect = sc.correct, cameraItems = cameraRight), n),
        status = lessonStatus(
            LessonFacts(
                locked = false,
                started = true,
                quizPassed = passed,
                signCheckPassed = camera.isNotEmpty() && cameraRight == camera.size,
                completed = passed && camera.all { answer(it.index) != null },
                cameraSigns = camera.sumOf { (it.value as Step.Camera).signs.size },
            )
        ),
    )
}

/** F-187: a practice set is never saved and never replaces a saved run. */
fun isSaved(activity: Activity): Boolean = activity != Activity.PRACTICE

/** F-187: Home's "Continue": the saved run with the newest savedAt (a tie: the first), never a practice set. */
fun latestRun(runs: List<SavedRun>): SavedRun? = runs.filter { isSaved(it.plan.activity) }.maxByOrNull { it.state.savedAt }
