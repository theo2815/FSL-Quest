package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val leads = mapOf("onBack" to "scr-53a", "onFlag" to "scr-60a")

private fun sample(mockup: String, state: (Text) -> ExamReviewState) = Sample(mockup, leads) { text, on ->
    ExamReviewScreen(state(text), text, onBack = on("onBack"), onFlag = { on("onFlag")() })
}

/** The gallery's sample states of SCR-58 (never in a release build). The exam, its items and the date are samples. */
val examReviewScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-58a", {
            val (a, b, c) = listOf("sign-a" to TextKeys.letter_a, "sign-b" to TextKeys.letter_b, "sign-c" to TextKeys.letter_c).map { (id, key) -> it.sampleSign(id, key) }
            ExamReviewState(
                "Alphabet Check 1", Count(7, 10),
                items = listOf(
                    ExamItem(1, ItemKind.WATCH_PICK, ItemResult.RIGHT),
                    ExamItem(2, ItemKind.MATCH, ItemResult.RIGHT),
                    ExamItem(3, ItemKind.WATCH_PICK, ItemResult.MISS, answer = b),
                    ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, a),
                    ExamItem(5, ItemKind.SIGN_CHECK, ItemResult.SKIPPED, c),
                    ExamItem(6, ItemKind.MATCH, ItemResult.RIGHT),
                    ExamItem(7, ItemKind.WATCH_PICK, ItemResult.RIGHT),
                    ExamItem(8, ItemKind.SIGN_CHECK, ItemResult.RIGHT, b),
                    ExamItem(9, ItemKind.WATCH_PICK, ItemResult.RIGHT),
                    ExamItem(10, ItemKind.MATCH, ItemResult.RIGHT),
                ),
            )
        }),
        sample(mockup = "scr-58b", { ExamReviewState("Alphabet Check 1", Count(7, 10), opens = "Dec 8, 5:00 PM") }),
    ),
)
