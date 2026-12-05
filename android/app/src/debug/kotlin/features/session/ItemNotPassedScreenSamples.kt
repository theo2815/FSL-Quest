package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-30's "On to the next item" (never in a release build). The sign and the counts are
 *  samples. SCR-56c is the same screen in an exam. */
val itemNotPassedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-30b", leads = mapOf("onClose" to "scr-10b", "onNext" to "scr-31a")) { text: Text, on: On ->
            ItemNotPassedScreen(ItemNotPassedState(Header(TextKeys.fq_name, run = Run.FINAL), Count(12, 20), text.signRef("sign-k", TextKeys.letter_k)), text, onClose = on("onClose"), onNext = on("onNext"))
        },
        // SCR-56: an exam camera item not passed after 3 tries; the exam moves on (FR-101).
        Sample(mockup = "scr-56c", leads = mapOf("onClose" to "scr-56h", "onNext" to "scr-56g")) { text: Text, on: On ->
            ItemNotPassedScreen(ItemNotPassedState(examHeader(620), Count(4, 10), text.signRef("sign-a", TextKeys.letter_a)), text, onClose = on("onClose"), onNext = on("onNext"))
        },
    ),
)
