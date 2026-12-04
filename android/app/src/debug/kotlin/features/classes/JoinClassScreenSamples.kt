package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private val base = mapOf("onBack" to "scr-52", "onNext" to "scr-51", "onSignUp" to null, "onNotNow" to null, "onHome" to "scr-52")

private fun sample(mockup: String, state: JoinClassState, leads: Map<String, String?> = base) =
    Sample(mockup, leads) { text, on ->
        JoinClassScreen(
            state, text, onBack = on("onBack"), onNext = { on("onNext")() }, onSignUp = on("onSignUp"),
            onNotNow = on("onNotNow"), onHome = on("onHome"),
        )
    }

/** The gallery's sample states of SCR-50 (never in a release build). The typed code is a sample. */
val joinClassScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-50a", JoinClassState(JoinStatus.TYPE)),
        sample(mockup = "scr-50b", JoinClassState(JoinStatus.WRONG, "K7P2QX")),
        sample(mockup = "scr-50c", JoinClassState(JoinStatus.WAIT)),
        sample(mockup = "scr-50d", JoinClassState(JoinStatus.GUEST), base + mapOf("onBack" to "scr-09a", "onSignUp" to "scr-03", "onNotNow" to "scr-09a")),
        sample(mockup = "scr-50e", JoinClassState(JoinStatus.OFFLINE)),
    ),
)
