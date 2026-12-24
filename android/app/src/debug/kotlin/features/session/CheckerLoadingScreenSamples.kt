package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckerFailure

private fun sample(mockup: String, state: CheckerLoadingState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    CheckerLoadingScreen(state, text, onClose = on("onClose"), onTryAgain = on("onTryAgain"), onSkip = on("onSkip"))
}

/** The gallery's sample states of SCR-18, and of SCR-56f (never in a release build). Ready, the app moves on to SCR-19 by itself; the
 *  gallery has no event for that, so scr-19 is opened from the list. */
val checkerLoadingScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-18a", CheckerLoadingState(Header(TextKeys.s10_l1, part = 2)), mapOf("onClose" to "scr-10a", "onTryAgain" to null, "onSkip" to "scr-23")),
        sample(
            mockup = "scr-18b", CheckerLoadingState(Header(TextKeys.s10_l1, cameraOff = true), failure = CheckerFailure.LOAD),
            mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-18a", "onSkip" to "scr-23"),
        ),
        // Too old: "Try again" is not drawn, so it leads nowhere.
        sample(
            mockup = "scr-18c", CheckerLoadingState(Header(TextKeys.s10_l1, cameraOff = true), failure = CheckerFailure.TOO_OLD),
            mapOf("onClose" to "scr-10a", "onTryAgain" to null, "onSkip" to "scr-23"),
        ),
        sample(
            mockup = "scr-18d", CheckerLoadingState(Header(TextKeys.s10_l1, cameraOff = true), failure = CheckerFailure.STOPPED),
            mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-18a", "onSkip" to "scr-23"),
        ),
        // SCR-56: the sign check is not working in an exam; skipping is the main way on (FR-45, FR-99).
        sample(
            mockup = "scr-56f", CheckerLoadingState(examHeader(665, cameraOff = true), failure = CheckerFailure.LOAD),
            mapOf("onClose" to "scr-56h", "onTryAgain" to "scr-56b", "onSkip" to "scr-56g"),
        ),
    ),
)
