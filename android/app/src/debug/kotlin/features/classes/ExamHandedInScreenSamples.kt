package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val exam = ExamHandedInState("Alphabet Check 1", Count(7, 10), skipped = 0, reviewOpens = "Dec 8, 5:00 PM", sent = true)
private val leads = mapOf("onBack" to "scr-53a", "onFlag" to "scr-60a")
private fun Text.missA() = ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, sampleSign("sign-a", TextKeys.letter_a))

private fun sample(mockup: String, state: (Text) -> ExamHandedInState) = Sample(mockup, leads) { text, on ->
    ExamHandedInScreen(state(text), text, onBack = on("onBack"), onFlag = { on("onFlag")() })
}

/** The gallery's sample states of SCR-57 (never in a release build). The exam, its result and the date are samples. */
val examHandedInScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        // Three camera items to flag: two not passed after 3 tries (FR-101), one skipped (FR-99).
        sample(mockup = "scr-57a", {
            exam.copy(
                skipped = 1, attempt = Count(1, 2),
                flag = listOf(
                    it.missA(),
                    ExamItem(5, ItemKind.SIGN_CHECK, ItemResult.SKIPPED, it.sampleSign("sign-c", TextKeys.letter_c)),
                    ExamItem(8, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, it.sampleSign("sign-b", TextKeys.letter_b)),
                ),
            )
        }),
        sample(mockup = "scr-57b", { exam.copy(timeUp = true, sent = false, offline = true) }),
        // Time is up while online: sent at once (FR-98), with one camera item to flag.
        sample(mockup = "scr-57c", { exam.copy(attempt = Count(2, 2), timeUp = true, flag = listOf(it.missA())) }),
    ),
)
