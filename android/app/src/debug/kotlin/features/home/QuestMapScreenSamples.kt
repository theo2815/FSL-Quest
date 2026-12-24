package ph.fslquest.app.features.home

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.StopKind
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

private fun sample(mockup: String, state: (Text) -> QuestMapState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    QuestMapScreen(
        state(text), text, onBack = on("onBack"), onNext = on("onNext"), onOpenStop = { on("onOpenStop")() }, onSignCheckLater = { on("onSignCheckLater")() },
        onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-10 (never in a release build). Its motion states wait for the island map (owner, 2026-12-04). */
val questMapScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-10a",
            { text ->
                QuestMapState(
                    CourseId.ALPHABET, firstVisit = true, backup = Backup.ON_PHONE, next = Next("lesson-alphabet-1", text.t(TextKeys.s10_l1), started = false),
                    stops = listOf(
                        Stop("lesson-alphabet-1", text.t(TextKeys.s10_l1), StopKind.LESSON, StopStatus.NOT_STARTED, next = true),
                        Stop("lesson-alphabet-2", text.t(TextKeys.s10_l2), StopKind.LESSON, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l1)),
                        Stop("lesson-alphabet-3", text.t(TextKeys.s10_l3), StopKind.LESSON, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l2)),
                        Stop("challenge-alphabet-1", text.t(TextKeys.s10_challenge), StopKind.CHALLENGE, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l3)),
                        Stop("final-alphabet", text.t(TextKeys.s10_final), StopKind.FINAL, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_all)),
                    ),
                )
            },
            mapOf("onBack" to "scr-09a", "onNext" to "scr-11", "onOpenStop" to "scr-11", "onSignCheckLater" to null, "onPractice" to "scr-36b", "onProgress" to "scr-35b", "onSettings" to "scr-38b"),
        ),
        sample(
            mockup = "scr-10b",
            { text ->
                QuestMapState(
                    CourseId.ALPHABET, firstVisit = false, offline = true, backup = Backup.WAITING, next = Next("lesson-alphabet-3", text.t(TextKeys.s10_l3), started = true),
                    stops = listOf(
                        Stop("lesson-alphabet-1", text.t(TextKeys.s10_l1), StopKind.LESSON, StopStatus.MASTERED),
                        Stop("lesson-alphabet-2", text.t(TextKeys.s10_l2), StopKind.LESSON, StopStatus.COMPLETED),
                        Stop("lesson-alphabet-3", text.t(TextKeys.s10_l3), StopKind.LESSON, StopStatus.IN_PROGRESS, next = true),
                        Stop("challenge-alphabet-1", text.t(TextKeys.s10_challenge), StopKind.CHALLENGE, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l3), needsInternet = true),
                        Stop("final-alphabet", text.t(TextKeys.s10_final), StopKind.FINAL, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_all)),
                    ),
                )
            },
            mapOf("onBack" to "scr-09b", "onNext" to "scr-12a", "onOpenStop" to "scr-12a", "onSignCheckLater" to null, "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a"),
        ),
        // Sign Check later (FR-134): the completed lesson shows again under the path.
        sample(
            mockup = "scr-10-later",
            { text ->
                QuestMapState(
                    CourseId.ALPHABET, firstVisit = false, offline = true, backup = Backup.WAITING, next = Next("lesson-alphabet-3", text.t(TextKeys.s10_l3), started = true),
                    stops = listOf(
                        Stop("lesson-alphabet-1", text.t(TextKeys.s10_l1), StopKind.LESSON, StopStatus.MASTERED),
                        Stop("lesson-alphabet-2", text.t(TextKeys.s10_l2), StopKind.LESSON, StopStatus.COMPLETED, signCheck = true),
                        Stop("lesson-alphabet-3", text.t(TextKeys.s10_l3), StopKind.LESSON, StopStatus.IN_PROGRESS, next = true),
                        Stop("challenge-alphabet-1", text.t(TextKeys.s10_challenge), StopKind.CHALLENGE, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l3), needsInternet = true),
                        Stop("final-alphabet", text.t(TextKeys.s10_final), StopKind.FINAL, StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_all)),
                    ),
                )
            },
            mapOf("onBack" to "scr-09b", "onNext" to "scr-12a", "onOpenStop" to "scr-12a", "onSignCheckLater" to "scr-19", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a"),
        ),
        sample(
            // F-067: every step of the course is done, so there is no next step and the map says what to do instead.
            mockup = "scr-10-done",
            { text ->
                QuestMapState(
                    CourseId.ALPHABET, firstVisit = false, backup = Backup.ON_PHONE, next = null,
                    stops = listOf(
                        Stop("lesson-alphabet-1", text.t(TextKeys.s10_l1), StopKind.LESSON, StopStatus.MASTERED),
                        Stop("lesson-alphabet-2", text.t(TextKeys.s10_l2), StopKind.LESSON, StopStatus.COMPLETED),
                        Stop("lesson-alphabet-3", text.t(TextKeys.s10_l3), StopKind.LESSON, StopStatus.MASTERED),
                        Stop("challenge-alphabet-1", text.t(TextKeys.s10_challenge), StopKind.CHALLENGE, StopStatus.COMPLETED),
                        Stop("final-alphabet", text.t(TextKeys.s10_final), StopKind.FINAL, StopStatus.COMPLETED),
                    ),
                )
            },
            mapOf("onBack" to "scr-09-done", "onNext" to null, "onOpenStop" to "scr-11", "onSignCheckLater" to null, "onPractice" to "scr-36b", "onProgress" to "scr-35-done", "onSettings" to "scr-38b"),
        ),
    ),
)
