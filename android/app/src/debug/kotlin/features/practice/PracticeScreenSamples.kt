package ph.fslquest.app.features.practice

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.LessonId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> PracticeState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    PracticeScreen(
        state(text), text,
        onReview = on("onReview"), onShuffle = on("onShuffle"), onReplay = { on("onReplay")() }, onSignCheckLater = { on("onSignCheckLater")() },
        onHome = on("onHome"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-36 (never in a release build). The lessons and their stars are samples. */
val practiceScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-36",
            { text ->
                PracticeState(
                    Backup.BACKED_UP, mistakes = 5,
                    lessons = listOf(
                        Replay(LessonId("lesson-1"), text.t(TextKeys.s36_r1), 3),
                        Replay(LessonId("lesson-2"), text.t(TextKeys.s36_r2), 2),
                        Replay(LessonId("lesson-3"), text.t(TextKeys.s36_r3), 1),
                    ),
                    someLocked = true,
                )
            },
            mapOf(
                "onReview" to "scr-37", "onShuffle" to "scr-37", "onReplay" to "scr-12a", "onSignCheckLater" to null,
                "onHome" to "scr-09b", "onProgress" to "scr-35a", "onSettings" to "scr-38a",
            ),
        ),
        // Sign Check later (FR-134): the state of scr-36 with one lesson to check.
        sample(
            mockup = "scr-36-later",
            { text ->
                PracticeState(
                    Backup.BACKED_UP, mistakes = 5,
                    lessons = listOf(
                        Replay(LessonId("lesson-1"), text.t(TextKeys.s36_r1), 3),
                        Replay(LessonId("lesson-2"), text.t(TextKeys.s36_r2), 2),
                        Replay(LessonId("lesson-3"), text.t(TextKeys.s36_r3), 1),
                    ),
                    someLocked = true,
                    signCheck = listOf(SignCheckItem(LessonId("lesson-1"), text.t(TextKeys.s36_r1))),
                )
            },
            mapOf(
                "onReview" to "scr-37", "onShuffle" to "scr-37", "onReplay" to "scr-12a", "onSignCheckLater" to "scr-19",
                "onHome" to "scr-09b", "onProgress" to "scr-35a", "onSettings" to "scr-38a",
            ),
        ),
        sample(
            mockup = "scr-36b",
            { PracticeState(Backup.ON_PHONE, mistakes = 0, lessons = listOf(Replay(LessonId("lesson-1"), it.t(TextKeys.s36_r1), 2)), someLocked = false) },
            mapOf(
                "onReview" to null, "onShuffle" to "scr-37", "onReplay" to "scr-12a", "onSignCheckLater" to null,
                "onHome" to "scr-09a", "onProgress" to "scr-35b", "onSettings" to "scr-38b",
            ),
        ),
        // A fresh guest (F-023): Lesson 1 is open and not played yet; the other lessons are locked.
        sample(
            mockup = "scr-36-unplayed",
            { PracticeState(Backup.ON_PHONE, mistakes = 0, lessons = listOf(Replay(LessonId("lesson-1"), it.t(TextKeys.s36_r1), null)), someLocked = true) },
            mapOf(
                "onReview" to null, "onShuffle" to "scr-37", "onReplay" to "scr-12a", "onSignCheckLater" to null,
                "onHome" to "scr-09a", "onProgress" to "scr-35b", "onSettings" to "scr-38b",
            ),
        ),
    ),
)
