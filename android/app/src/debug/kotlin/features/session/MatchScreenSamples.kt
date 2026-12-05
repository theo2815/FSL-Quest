package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> MatchState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    MatchScreen(state(text), text, onClose = on("onClose"), onPick = { _, _ -> on("onPick")() }, onNext = on("onNext"))
}

private val header = Header(TextKeys.s10_l1, part = 1)
private val signs = listOf(TextKeys.match_s1, TextKeys.match_s2, TextKeys.match_s3)
private val meanings = listOf(TextKeys.letter_c, TextKeys.letter_a, TextKeys.letter_e)

/** The gallery's sample states of SCR-14 (never in a release build): a right pair, a chosen sign waiting for its letter,
 *  and a pair that does not match; then every pair settled, with Next. The signs and letters are samples until the
 *  lesson content exists. */
val matchScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-14",
            { text ->
                val s = signs.map { text.t(it) }
                val m = meanings.map { text.t(it) }
                MatchState(
                    header, Count(4, 5),
                    listOf(MatchItem(s[0], PairMark.RIGHT), MatchItem(s[1], chosen = true), MatchItem(s[2], PairMark.MISS)),
                    listOf(MatchItem(m[0], PairMark.RIGHT), MatchItem(m[1]), MatchItem(m[2], PairMark.MISS)),
                )
            },
            mapOf("onClose" to "scr-10a", "onPick" to "scr-14-settled", "onNext" to null),
        ),
        sample(
            mockup = "scr-14-settled",
            { text -> MatchState(header, Count(4, 5), signs.map { MatchItem(text.t(it), PairMark.RIGHT) }, meanings.map { MatchItem(text.t(it), PairMark.RIGHT) }) },
            mapOf("onClose" to "scr-10a", "onPick" to null, "onNext" to "scr-15b"),
        ),
        // Draft signs with no picture yet: each box names its sign as a stand-in (F-179).
        sample(
            mockup = "scr-14-standin",
            { text ->
                MatchState(
                    header, Count(4, 5),
                    listOf("letter C", "letter A", "letter E").map { MatchItem(text.t(TextKeys.s13_standin, Slots.sign to it)) },
                    meanings.map { MatchItem(text.t(it)) },
                    photo = true,
                )
            },
            mapOf("onClose" to "scr-10a", "onPick" to "scr-14", "onNext" to null),
        ),
    ),
)
