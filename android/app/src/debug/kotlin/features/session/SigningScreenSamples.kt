package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val lesson = SigningState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), TextKeys.letter_a, tries = Count(1, 3), hold = Hold(left = 2, window = 3))

private fun sample(mockup: String, state: SigningState, leads: Map<String, String?> = mapOf("onClose" to "scr-10a", "onSkip" to "scr-23")) =
    Sample(mockup, leads) { text: Text, on: On -> SigningScreen(state, text, onClose = on("onClose"), onSkip = on("onSkip")) }

/** The gallery's sample states of SCR-20, and of SCR-27 (never in a release build). The sign, the counts and the seconds are samples.
 *  Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list. */
val signingScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-20a", lesson),
        sample(mockup = "scr-20b", lesson.copy(noHands = true)),
        // SCR-27: A is passed, B is checked now, C waits (FR-34).
        sample(
            mockup = "scr-27c",
            lesson.copy(
                header = Header(TextKeys.s10_challenge, run = Run.CHALLENGE), count = Count(4, 10), sign = TextKeys.letter_b,
                row = listOf(RowSign(TextKeys.letter_a, RowMark.PASSED), RowSign(TextKeys.letter_b, RowMark.NOW), RowSign(TextKeys.letter_c, RowMark.UP_NEXT)),
            ),
            mapOf("onClose" to "scr-10b", "onSkip" to "scr-28b"),
        ),
    ),
)
