package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> SignMissedState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    SignMissedScreen(state(text), text, onClose = on("onClose"), onTryAgain = on("onTryAgain"), onSkip = on("onSkip"))
}

/** The gallery's sample states of SCR-22 (never in a release build). The sign, the counts and the hint are samples. */
val signMissedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-22a", { SignMissedState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), it.signRef("sign-a", TextKeys.letter_a), Miss(tries = Count(2, 3), hint = TextKeys.s22_hint)) },
            mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-20a", "onSkip" to "scr-23"),
        ),
        sample(
            mockup = "scr-22b", { SignMissedState(Header(TextKeys.s10_l1, cameraOff = true), Count(1, 3), it.signRef("sign-a", TextKeys.letter_a), miss = null) },
            mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-19", "onSkip" to "scr-23"),
        ),
    ),
)
