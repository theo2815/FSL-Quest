package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-23 (never in a release build). The lesson is a sample. */
val skippedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-23", leads = mapOf("onClose" to "scr-10a", "onContinue" to "scr-24b")) { text: Text, on: On ->
            SkippedScreen(SkippedState(Header(TextKeys.s10_l1), lesson = 1), text, onClose = on("onClose"), onContinue = on("onContinue"))
        },
    ),
)
