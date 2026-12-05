package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> WatchPickState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    WatchPickScreen(state(text), text, onClose = on("onClose"), onPick = { on("onPick")() }, onNext = on("onNext"))
}

private val header = Header(TextKeys.s10_l1, part = 1)

/** An exam of 20 minutes with the teacher's title, used by every SCR-56 and SCR-62 sample; the seconds left are a fixed
 *  sample value. The title key is not shown while the typed title is set. */
internal fun examHeader(left: Int, offline: Boolean = false, cameraOff: Boolean = false) =
    Header(TextKeys.fq_name, typed = "Alphabet Check 1", run = Run.EXAM, timer = Timer(left, 1200), offline = offline, cameraOff = cameraOff)
private val count = Count(1, 5)
private fun letters(text: Text, b: PickMark? = null, d: PickMark? = null) = listOf(
    PickOption(text.t(TextKeys.letter_a)), PickOption(text.t(TextKeys.letter_b), b), PickOption(text.t(TextKeys.letter_c)), PickOption(text.t(TextKeys.letter_d), d),
)

/** The gallery's sample states of SCR-13, and of SCR-27, SCR-37 and SCR-56 (never in a release build). The question and its letters are samples until the
 *  lesson content exists. */
val watchPickScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-13a", { WatchPickState(header, count, letters(it)) }, mapOf("onClose" to "scr-10a", "onPick" to "scr-13b", "onNext" to null)),
        sample(
            mockup = "scr-13b",
            { WatchPickState(header, count, letters(it, b = PickMark.RIGHT), PickResult(right = true, it.t(TextKeys.letter_b))) },
            mapOf("onClose" to "scr-10a", "onPick" to null, "onNext" to "scr-14"),
        ),
        sample(
            mockup = "scr-13c",
            { WatchPickState(header, count, letters(it, b = PickMark.ANSWER, d = PickMark.MISS), PickResult(right = false, it.t(TextKeys.letter_b))) },
            mapOf("onClose" to "scr-10a", "onPick" to null, "onNext" to "scr-14"),
        ),
        // A draft sign with no picture yet: the box names it as a stand-in (F-179).
        sample(
            mockup = "scr-13-standin",
            { WatchPickState(header, count, letters(it), box = it.t(TextKeys.s13_standin, Slots.sign to "letter A"), photo = true) },
            mapOf("onClose" to "scr-10a", "onPick" to "scr-13b", "onNext" to null),
        ),
        // SCR-27: the same screen as a Challenge item (FR-34, FR-128).
        sample(
            mockup = "scr-27a", { WatchPickState(Header(TextKeys.s10_challenge, run = Run.CHALLENGE), Count(3, 10), letters(it)) },
            mapOf("onClose" to "scr-10b", "onPick" to null, "onNext" to null),
        ),
        // SCR-37: the same screen in a practice set, "Review my mistakes" (FR-67, FR-69).
        sample(
            mockup = "scr-37",
            { text ->
                WatchPickState(
                    Header(TextKeys.s31b_review, run = Run.PRACTICE), Count(2, 5),
                    listOf(TextKeys.letter_b, TextKeys.letter_c, TextKeys.letter_d, TextKeys.letter_e).map { PickOption(text.t(it)) },
                )
            },
            mapOf("onClose" to "scr-36", "onPick" to null, "onNext" to null),
        ),
        // SCR-56: the same screen as an exam item, with the countdown and no character (FR-98, NFR-41).
        sample(
            mockup = "scr-56a", { WatchPickState(examHeader(760), Count(3, 10), letters(it)) },
            mapOf("onClose" to "scr-56h", "onPick" to "scr-56i", "onNext" to null),
        ),
        // SCR-56: the answer tapped shows as chosen, with no right or wrong; Next goes on (NFR-41).
        sample(
            mockup = "scr-56i", { WatchPickState(examHeader(742), Count(3, 10), letters(it), chosen = 1) },
            mapOf("onClose" to "scr-56h", "onPick" to null, "onNext" to "scr-56b"),
        ),
        // SCR-56: reopened offline in the last minute; the timer kept running (NFR-41, NFR-42, FR-98).
        sample(
            mockup = "scr-56g", { WatchPickState(examHeader(58, offline = true), Count(7, 10), letters(it), resumed = true) },
            mapOf("onClose" to "scr-56h", "onPick" to null, "onNext" to null),
        ),
    ),
)
