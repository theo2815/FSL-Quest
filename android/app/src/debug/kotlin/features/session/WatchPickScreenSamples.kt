package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: WatchPickState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    WatchPickScreen(state, text, onClose = on("onClose"), onPick = { on("onPick")() }, onNext = on("onNext"))
}

private val header = Header(TextKeys.s10_l1, part = 1)
private val count = Count(1, 5)
private fun letters(b: PickMark? = null, d: PickMark? = null) = listOf(
    PickOption(TextKeys.letter_a), PickOption(TextKeys.letter_b, b), PickOption(TextKeys.letter_c), PickOption(TextKeys.letter_d, d),
)

/** The gallery's sample states of SCR-13 (never in a release build). The question and its letters are samples until the
 *  lesson content exists. */
val watchPickScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-13a", WatchPickState(header, count, letters()), mapOf("onClose" to "scr-10a", "onPick" to "scr-13b", "onNext" to null)),
        sample(
            mockup = "scr-13b",
            WatchPickState(header, count, letters(b = PickMark.RIGHT), PickResult(right = true, TextKeys.letter_b)),
            mapOf("onClose" to "scr-10a", "onPick" to null, "onNext" to "scr-14"),
        ),
        sample(
            mockup = "scr-13c",
            WatchPickState(header, count, letters(b = PickMark.ANSWER, d = PickMark.MISS), PickResult(right = false, TextKeys.letter_b)),
            mapOf("onClose" to "scr-10a", "onPick" to null, "onNext" to "scr-14"),
        ),
        // SCR-27: the same screen as a Challenge item (FR-34, FR-128).
        sample(
            mockup = "scr-27a", WatchPickState(Header(TextKeys.s10_challenge, run = Run.CHALLENGE), Count(3, 10), letters()),
            mapOf("onClose" to "scr-10b", "onPick" to null, "onNext" to null),
        ),
        // SCR-37: the same screen in a practice set, "Review my mistakes" (FR-67, FR-69).
        sample(
            mockup = "scr-37",
            WatchPickState(
                Header(TextKeys.s31b_review, run = Run.PRACTICE), Count(2, 5),
                listOf(PickOption(TextKeys.letter_b), PickOption(TextKeys.letter_c), PickOption(TextKeys.letter_d), PickOption(TextKeys.letter_e)),
            ),
            mapOf("onClose" to "scr-36", "onPick" to null, "onNext" to null),
        ),
    ),
)
