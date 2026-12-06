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

/** The gallery's sample states of SCR-24 (never in a release build). The stars, points, badges, cards and lessons are samples. */
val lessonSummaryScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-24a",
            { text ->
                LessonSummaryState(header, lesson = 1, stars = 2, next = text.t(TextKeys.s10_l2), mastered = true, points = 60, opened = true,
                    badges = listOf(
                        BadgeLine(text.t(TextKeys.badge_first), text.t(TextKeys.badge_first_rule)),
                        BadgeLine(text.t(TextKeys.badge_perfect), text.t(TextKeys.badge_perfect_rule)),
                    ),
                    cardsOpened = listOf(text.t(TextKeys.course_everyday), text.t(TextKeys.course_school), text.t(TextKeys.course_health)),
                    island = NextIsland(2, text.t(TextKeys.bao_lesson_topic_l2)),
                )
            },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to "scr-25"),
        ),
        sample(
            mockup = "scr-24b",
            { text ->
                LessonSummaryState(header, lesson = 1, stars = 3, next = text.t(TextKeys.s10_l2), again = true,
                    badges = listOf(
                        BadgeLine(text.t(TextKeys.badge_first), text.t(TextKeys.badge_first_rule)),
                        BadgeLine(text.t(TextKeys.badge_perfect), text.t(TextKeys.badge_perfect_rule)),
                    ),
                    cardsOpened = listOf(text.t(TextKeys.course_everyday), text.t(TextKeys.course_school), text.t(TextKeys.course_health)),
                )
            },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to "scr-25"),
        ),
        // Mastered in a lesson with no camera step: the line does not claim a Sign Check (FR-48).
        sample(
            mockup = "scr-24-nocamera",
            { text ->
                LessonSummaryState(header.copy(noCamera = true), lesson = 1, stars = 2, next = text.t(TextKeys.s10_l2), mastered = true, points = 60, badges = listOf(BadgeLine(text.t(TextKeys.badge_first), text.t(TextKeys.badge_first_rule))), opened = true,
                    island = NextIsland(2, text.t(TextKeys.bao_lesson_topic_l2)),
                )
            },
            mapOf("onClose" to "scr-10a", "onContinue" to "scr-10b", "onSeeBadge" to "scr-25"),
        ),
    ),
)
