package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: QuizResultState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    QuizResultScreen(state, text, onClose = on("onClose"), onRetry = on("onRetry"), onReview = on("onReview"), onGo = on("onGo"), onPracticeList = on("onPracticeList"))
}

private val header = Header(TextKeys.s10_l1)

/** The gallery's sample states of SCR-15 (never in a release build). The counts, stars and points are samples. */
val quizResultScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-15a", QuizResultState(header, right = 2, total = 5, need = 3),
            mapOf("onClose" to "scr-10a", "onRetry" to "scr-13a", "onReview" to "scr-12a", "onGo" to null),
        ),
        sample(
            mockup = "scr-15b", QuizResultState(header, right = 4, total = 5, need = 3, passed = QuizPassed(stars = 2, points = 40)),
            mapOf("onClose" to "scr-10a", "onRetry" to null, "onReview" to null, "onGo" to "scr-16"),
        ),
        // Passed in a lesson with no camera step: Continue goes on to the results (FR-48).
        sample(
            mockup = "scr-15-nocamera", QuizResultState(header.copy(noCamera = true), right = 4, total = 5, need = 3, passed = QuizPassed(stars = 2, points = 40)),
            mapOf("onClose" to "scr-10a", "onRetry" to null, "onReview" to null, "onGo" to "scr-24-nocamera"),
        ),
        // Passed on a replay: no points line (FR-56).
        sample(
            mockup = "scr-15-replay", QuizResultState(header, right = 5, total = 5, need = 3, passed = QuizPassed(stars = 3, points = null)),
            mapOf("onClose" to "scr-10a", "onRetry" to null, "onReview" to null, "onGo" to "scr-16"),
        ),
        // SCR-37: the end of a practice set, no stars and no points (FR-69, F-037, F-048).
        sample(
            mockup = "scr-37-end", QuizResultState(Header(TextKeys.s31b_review, run = Run.PRACTICE), right = 4, total = 5, need = 3, practice = PracticeEnd(cleared = 3, left = 2)),
            mapOf("onClose" to "scr-36", "onRetry" to null, "onReview" to null, "onGo" to null, "onPracticeList" to "scr-36"),
        ),
    ),
)
