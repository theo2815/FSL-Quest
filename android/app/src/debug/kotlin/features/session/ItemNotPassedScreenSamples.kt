package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-30's "On to the next item" (never in a release build). The sign and the counts are
 *  samples. The exam's state of the same screen (SCR-56c) comes with UB-49. */
val itemNotPassedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-30b", leads = mapOf("onClose" to "scr-10b", "onNext" to "scr-31a")) { text: Text, on: On ->
            ItemNotPassedScreen(ItemNotPassedState(Header(TextKeys.fq_name, run = Run.FINAL), Count(12, 20), TextKeys.letter_k), text, onClose = on("onClose"), onNext = on("onNext"))
        },
    ),
)
