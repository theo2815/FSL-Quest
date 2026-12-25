package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason

private fun lesson(text: Text) = SigningState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), tries = Count(1, 3))

private fun sample(mockup: String, state: (Text) -> SigningState, leads: Map<String, String?> = mapOf("onClose" to "scr-10a", "onSkip" to "scr-23")) =
    Sample(mockup, leads) { text: Text, on: On -> SigningScreen(state(text), text, onClose = on("onClose"), onSkip = on("onSkip")) }

/** The gallery's sample states of SCR-20, and of SCR-27 (never in a release build). The sign and the counts are samples.
 *  Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list. */
val signingScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-20a", ::lesson),
        sample(mockup = "scr-20b", { lesson(it).copy(reason = CannotSeeReason.NO_HAND) }),
        sample(mockup = "scr-20c", { lesson(it).copy(reason = CannotSeeReason.PARTLY_OUT) }),
        sample(mockup = "scr-20d", { lesson(it).copy(reason = CannotSeeReason.TOO_DARK) }),
        sample(mockup = "scr-20e", { lesson(it).copy(reason = CannotSeeReason.TOO_FAR) }),
        sample(mockup = "scr-20f", { lesson(it).copy(cameraOn = false) }),
        sample(mockup = "scr-20l", { lesson(it).copy(tooDark = true) }), // the dark room, before any answer
        // SCR-27: A is passed, B is checked now, C waits (FR-34).
        sample(
            mockup = "scr-27c",
            { text ->
                val (a, b, c) = listOf("sign-a" to TextKeys.letter_a, "sign-b" to TextKeys.letter_b, "sign-c" to TextKeys.letter_c).map { text.signRef(it.first, it.second) }
                lesson(text).copy(
                    header = Header(TextKeys.s10_challenge, run = Run.CHALLENGE), count = Count(4, 10), sign = b,
                    row = listOf(RowSign(a, RowMark.PASSED), RowSign(b, RowMark.NOW), RowSign(c, RowMark.UP_NEXT)),
                )
            },
            mapOf("onClose" to "scr-10b", "onSkip" to "scr-28b"),
        ),
    ),
)
