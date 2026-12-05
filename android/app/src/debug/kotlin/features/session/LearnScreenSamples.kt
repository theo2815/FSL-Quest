package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.SignId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> LearnState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    LearnScreen(
        state(text), text,
        onClose = on("onClose"), onNext = on("onNext"), onBack = on("onBack"), onHalf = on("onHalf"), onPause = on("onPause"), onTryAgain = on("onTryAgain"),
    )
}

/** Until the FSL reviewer's words exist, every how-to line holds their placeholder. */
private fun card(text: Text, id: String, word: TextKey, others: Pair<TextKey, TextKey>, box: TextKey, photo: Boolean = false, also: Boolean = false): LearnSign {
    val reviewer = text.t(TextKeys.reviewer_words)
    return LearnSign(
        SignId(id), text.t(word), text.t(others.first) to text.t(others.second), text.t(box), photo,
        also = if (also) reviewer else null, howTo = Triple(reviewer, reviewer, reviewer), mistake = reviewer,
    )
}
private fun thankYou(text: Text, box: TextKey = TextKeys.s12c_video, also: Boolean = false) =
    card(text, "sign-thank-you", TextKeys.s12b_word, TextKeys.s12b_other1 to TextKeys.s12b_other2, box, also = also)
private val lesson2 = Header(TextKeys.s09b_next_name, part = 0)
private val later = mapOf("onClose" to "scr-10b", "onNext" to "scr-13a", "onBack" to "scr-12a", "onHalf" to null, "onPause" to null)

/** The gallery's sample states of SCR-12 (never in a release build). The lesson names, the signs and their meanings are
 *  samples until the lesson content exists. */
val learnScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-12a",
            { text ->
                LearnState(
                    Header(TextKeys.s10_l1, part = 0), Count(1, 5),
                    card(text, "sign-a", TextKeys.s12a_word, TextKeys.s12a_other1 to TextKeys.s12a_other2, TextKeys.s12a_photo, photo = true),
                    resumed = true,
                )
            },
            mapOf("onClose" to "scr-10a", "onNext" to "scr-12b", "onBack" to null, "onHalf" to null, "onPause" to null, "onTryAgain" to null),
        ),
        sample(
            mockup = "scr-12b",
            { LearnState(lesson2, Count(2, 5), thankYou(it, TextKeys.s12b_video, also = true), half = true, open = true) },
            later + ("onTryAgain" to null),
        ),
        sample(mockup = "scr-12c", { LearnState(lesson2, Count(2, 5), thankYou(it), media = LearnMedia.LOADING) }, later + ("onTryAgain" to null)),
        sample(
            mockup = "scr-12d",
            { LearnState(lesson2.copy(offline = true), Count(2, 5), thankYou(it), media = LearnMedia.MISSING) },
            later + ("onTryAgain" to "scr-12c"),
        ),
    ),
)
