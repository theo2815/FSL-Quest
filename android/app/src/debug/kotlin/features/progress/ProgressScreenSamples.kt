package ph.fslquest.app.features.progress

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

private fun sample(mockup: String, state: (Text) -> ProgressState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    ProgressScreen(
        state(text), text,
        onOpenCourse = { on("onOpenCourse")() }, onCertificate = { on("onCertificate")() }, onNext = on("onNext"),
        onHome = on("onHome"), onPractice = on("onPractice"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-35 (never in a release build). The numbers are samples. */
val progressScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-35a",
            { text ->
            ProgressState(
                Backup.BACKED_UP, Next("lesson-everyday-2", text.t(TextKeys.s09b_next_name), started = true),
                Done(
                    stars = Of(14, 36), points = 320, badges = Of(2, 6),
                    courses = listOf(
                        CourseProgress(CourseId.ALPHABET, 100, StopStatus.COMPLETED),
                        CourseProgress(CourseId.EVERYDAY, 40, StopStatus.IN_PROGRESS),
                        CourseProgress(CourseId.SCHOOL, 0, StopStatus.NOT_STARTED),
                        CourseProgress(CourseId.HEALTH, 0, StopStatus.NOT_STARTED),
                    ),
                    badgeList = BadgeId.entries.map { it to (it == BadgeId.FIRST || it == BadgeId.ALPHA) },
                ),
            )
            },
            mapOf(
                "onOpenCourse" to "scr-10b", "onCertificate" to "scr-32", "onNext" to "scr-10b",
                "onHome" to "scr-09b", "onPractice" to "scr-36", "onSettings" to "scr-38a",
            ),
        ),
        sample(
            mockup = "scr-35b",
            { text -> ProgressState(Backup.ON_PHONE, Next("lesson-alphabet-1", text.t(TextKeys.s09_next_name), started = false)) },
            mapOf(
                "onOpenCourse" to null, "onCertificate" to null, "onNext" to "scr-10a",
                "onHome" to "scr-09a", "onPractice" to "scr-36b", "onSettings" to "scr-38b",
            ),
        ),
        sample(
            // F-067: all four courses done, so there is no next step and the side says so instead. The numbers are samples.
            mockup = "scr-35-done",
            {
                ProgressState(
                    Backup.ON_PHONE, next = null,
                    done = Done(
                        stars = Of(30, 36), points = 1240, badges = Of(5, 6),
                        courses = CourseId.entries.map { CourseProgress(it, 100, StopStatus.COMPLETED) },
                        badgeList = BadgeId.entries.map { it to (it != BadgeId.CAMERA) },
                    ),
                )
            },
            mapOf(
                "onOpenCourse" to "scr-10-done", "onCertificate" to null, "onNext" to null,
                "onHome" to "scr-09-done", "onPractice" to "scr-36b", "onSettings" to "scr-38b",
            ),
        ),
    ),
)
