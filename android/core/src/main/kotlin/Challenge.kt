package ph.fslquest.core

import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus

// A Challenge's status and its close call (F-059, F-183; FR-34, FR-35, FR-48), the website's core/challenge.ts.
// Examples: shared/rules/challenge-status.json, close-call.json.

/** FR-35: the lesson rule applied to a Challenge; with no camera item (cameraSigns 0) the quiz alone decides (FR-48). */
fun challengeStatus(i: LessonFacts): Status = lessonStatus(i)

/** A result at or under numbers.json challenge.closeCallPercent, in whole numbers: Bao says a softer line. */
fun closeCall(correct: Int, total: Int, n: Numbers): Boolean = correct * 100 <= total * n.challenge.closeCallPercent
