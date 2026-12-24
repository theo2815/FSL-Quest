package ph.fslquest.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.lessonStatus

/** FR-134 (F-198, F-199): Sign Check later is offered for a lesson whose quiz is passed and whose Sign Check is not. */
class SignCheckLaterTest {
    private val row = Best(quiz = 5, stars = 3, points = 50, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-05T09:00:00Z")

    @Test
    fun `FR-134 offered when the quiz is passed Sign Check is not and the lesson has camera signs`() {
        assertTrue(signCheckLater(row, cameraSigns = 1))
    }

    @Test
    fun `not offered with no best row a quiz not passed a Sign Check passed or no camera sign`() {
        // Quiz passed but left at its camera step: the lesson's own saved run resumes there, and a camera-only pass could
        // never complete it (F-268).
        assertFalse(signCheckLater(row.copy(completed = false), cameraSigns = 3))
        assertFalse(signCheckLater(null, cameraSigns = 3))
        assertFalse(signCheckLater(row.copy(quizPassed = false, completed = false), cameraSigns = 3))
        assertFalse(signCheckLater(row.copy(signCheckPassed = true), cameraSigns = 3))
        assertFalse(signCheckLater(row, cameraSigns = 0))
    }

    @Test
    fun `FR-134 a lesson passed by quiz alone reads completed with camera signs and mastered after the camera pass`() {
        val facts = LessonFacts(locked = false, started = true, quizPassed = true, signCheckPassed = false, completed = true, cameraSigns = 3)
        assertEquals(Status.COMPLETED, lessonStatus(facts))
        assertEquals(Status.MASTERED, lessonStatus(facts.copy(signCheckPassed = true)))
    }
}
