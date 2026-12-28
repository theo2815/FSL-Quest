package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.MissHint

private fun sample(mockup: String, state: (Text) -> SignMissedState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    SignMissedScreen(state(text), text, onClose = on("onClose"), onTryAgain = on("onTryAgain"), onSkip = on("onSkip"))
}

private fun missed(text: Text, miss: Miss) = SignMissedState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), miss)

private val leads = mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-20a", "onSkip" to "scr-23")

/** The gallery's sample states of SCR-22 (never in a release build). The sign, the counts and the hint are samples. */
val signMissedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-22a", { missed(it, Miss(tries = Count(2, 3), hint = MissHint.SIGN_SLOWER)) }, leads),
        sample(
            mockup = "scr-22b", { SignMissedState(Header(TextKeys.s10_l1, cameraOff = true), Count(1, 3), it.signRef("sign-a", TextKeys.letter_a), miss = null) },
            mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-19", "onSkip" to "scr-23"),
        ),
        sample(mockup = "scr-22c", { missed(it, Miss(tries = Count(2, 3), hint = MissHint.MORE_LIGHT)) }, leads),
        sample(mockup = "scr-22d", { missed(it, Miss(tries = Count(2, 3), hint = MissHint.MOVE_CLOSER_OR_FARTHER)) }, leads),
        sample(mockup = "scr-22e", { missed(it, Miss(tries = Count(3, 3), hint = MissHint.SIGN_SLOWER, onlySkip = true)) }, leads + ("onTryAgain" to null)),
        sample(mockup = "scr-22f", { missed(it, Miss(tries = Count(2, 3), hint = MissHint.MAKE_THE_MOVE)) }, leads),
    ),
)
