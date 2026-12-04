package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: SignCheckReadyState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    SignCheckReadyScreen(state, text, onClose = on("onClose"), onStart = on("onStart"), onSkip = on("onSkip"))
}

/** The gallery's sample states of SCR-19, and of SCR-27, SCR-30, SCR-56 and SCR-62 (never in a release build). The sign and the counts
 *  are samples until the lesson content exists. */
val signCheckReadyScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-19", SignCheckReadyState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), TextKeys.letter_a, tries = Count(1, 3)),
            mapOf("onClose" to "scr-10a", "onStart" to "scr-20a", "onSkip" to "scr-23"),
        ),
        // SCR-27: a Challenge item of 3 signs in a row, each checked on its own (FR-34).
        sample(
            mockup = "scr-27b",
            SignCheckReadyState(
                Header(TextKeys.s10_challenge, run = Run.CHALLENGE), Count(4, 10), TextKeys.letter_a, tries = Count(1, 3),
                row = listOf(RowSign(TextKeys.letter_a, RowMark.UP_NEXT), RowSign(TextKeys.letter_b, RowMark.UP_NEXT), RowSign(TextKeys.letter_c, RowMark.UP_NEXT)),
            ),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-27c", "onSkip" to "scr-28b"),
        ),
        // SCR-30: a Final Quest camera item; the skip says first that it counts as not passed (FR-38).
        sample(
            mockup = "scr-30a", SignCheckReadyState(Header(TextKeys.fq_name, run = Run.FINAL), Count(12, 20), TextKeys.letter_k, tries = Count(1, 3)),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-30b", "onSkip" to "scr-30b"),
        ),
        // SCR-56: an exam camera item: the countdown, 3 tries, no character; the skip is saved as Skipped (camera).
        sample(
            mockup = "scr-56b", SignCheckReadyState(examHeader(665), Count(4, 10), TextKeys.letter_a, tries = Count(1, 3)),
            mapOf("onClose" to "scr-56h", "onStart" to "scr-56c", "onSkip" to "scr-56g"),
        ),
        // SCR-62: the one exam item the teacher allowed again (FR-100); no timer. My results (SCR-61) comes with UB-50.
        sample(
            mockup = "scr-62",
            SignCheckReadyState(Header(TextKeys.fq_name, typed = "Alphabet Check 1", run = Run.REDO), Count(5, 10), TextKeys.letter_c, tries = Count(1, 3)),
            mapOf("onClose" to null, "onStart" to null, "onSkip" to null),
        ),
    ),
)
