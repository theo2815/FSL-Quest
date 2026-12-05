package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> LessonSummaryState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    LessonSummaryScreen(state(text), text, onClose = on("onClose"), onContinue = on("onContinue"), onSeeBadge = on("onSeeBadge"))
}

private val header = Header(TextKeys.s10_l1)

/** The gallery's sample states of SCR-24 (never in a release build). The stars, points, badge and lessons are samples. */
val lessonSummaryScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-24a",
            { text ->
                LessonSummaryState(header, lesson = 1, stars = 2, next = text.t(TextKeys.s10_l2), mastered = true, points = 60, badge = TextKeys.badge_first, opened = true,
                    island = NextIsland(2, text.t(TextKeys.bao_lesson_topic_l2)),
                )
            },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to "scr-25"),
        ),
        sample(
            mockup = "scr-24b", { LessonSummaryState(header, lesson = 1, stars = 3, next = it.t(TextKeys.s10_l2), again = true) },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to null),
        ),
        // Mastered in a lesson with no camera step: the line does not claim a Sign Check (FR-48).
        sample(
            mockup = "scr-24-nocamera",
            { text ->
                LessonSummaryState(header.copy(noCamera = true), lesson = 1, stars = 2, next = text.t(TextKeys.s10_l2), mastered = true, points = 60, badge = TextKeys.badge_first, opened = true,
                    island = NextIsland(2, text.t(TextKeys.bao_lesson_topic_l2)),
                )
            },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to "scr-25"),
        ),
    ),
)
