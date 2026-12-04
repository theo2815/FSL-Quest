package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, noHands: Boolean) = Sample(mockup, mapOf("onClose" to "scr-10a", "onSkip" to "scr-23")) { text: Text, on: On ->
    SigningScreen(
        SigningState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), TextKeys.letter_a, tries = Count(1, 3), hold = Hold(left = 2, window = 3), noHands = noHands),
        text, onClose = on("onClose"), onSkip = on("onSkip"),
    )
}

/** The gallery's sample states of SCR-20 (never in a release build). The sign, the counts and the seconds are samples.
 *  Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list. */
val signingScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-20a", noHands = false),
        sample(mockup = "scr-20b", noHands = true),
    ),
)
