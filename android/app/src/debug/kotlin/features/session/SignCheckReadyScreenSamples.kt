package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-19 (never in a release build). The sign and the counts are samples until the
 *  lesson content exists. */
val signCheckReadyScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-19", leads = mapOf("onClose" to "scr-10a", "onStart" to "scr-20a", "onSkip" to "scr-23")) { text: Text, on: On ->
            SignCheckReadyScreen(
                SignCheckReadyState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), TextKeys.letter_a, tries = Count(1, 3)), text,
                onClose = on("onClose"), onStart = on("onStart"), onSkip = on("onSkip"),
            )
        },
    ),
)
