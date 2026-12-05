package ph.fslquest.app.features.home

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

private fun sample(mockup: String, state: (Text) -> QuestMapState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    QuestMapScreen(
        state(text), text, onBack = on("onBack"), onNext = on("onNext"), onOpenStop = { on("onOpenStop")() },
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
                    CourseId.ALPHABET, firstVisit = true, backup = Backup.ON_PHONE, next = Next(text.t(TextKeys.s10_l1), started = false),
                    stops = listOf(
                        Stop("l1", text.t(TextKeys.s10_l1), StopStatus.NOT_STARTED, next = true),
                        Stop("l2", text.t(TextKeys.s10_l2), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l1)),
                        Stop("l3", text.t(TextKeys.s10_l3), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l2)),
                        Stop("c1", text.t(TextKeys.s10_challenge), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l3)),
                        Stop("fq", text.t(TextKeys.s10_final), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_all)),
                    ),
                )
            },
            mapOf("onBack" to "scr-09a", "onNext" to "scr-11", "onOpenStop" to "scr-11", "onPractice" to "scr-36b", "onProgress" to "scr-35b", "onSettings" to "scr-38b"),
        ),
        sample(
            mockup = "scr-10b",
            { text ->
                QuestMapState(
                    CourseId.ALPHABET, firstVisit = false, offline = true, backup = Backup.WAITING, next = Next(text.t(TextKeys.s10_l3), started = true),
                    stops = listOf(
                        Stop("l1", text.t(TextKeys.s10_l1), StopStatus.MASTERED),
                        Stop("l2", text.t(TextKeys.s10_l2), StopStatus.COMPLETED),
                        Stop("l3", text.t(TextKeys.s10_l3), StopStatus.IN_PROGRESS, next = true),
                        Stop("c1", text.t(TextKeys.s10_challenge), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_l3), needsInternet = true),
                        Stop("fq", text.t(TextKeys.s10_final), StopStatus.LOCKED, opens = text.t(TextKeys.s10_opens_all)),
                    ),
                )
            },
            mapOf("onBack" to "scr-09b", "onNext" to "scr-12a", "onOpenStop" to "scr-12a", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a"),
        ),
    ),
)
