package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-21 (never in a release build). The sign and the count are samples. */
val signPassedScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-21", leads = mapOf("onClose" to "scr-10a", "onNext" to "scr-24a", "onSkip" to "scr-23")) { text: Text, on: On ->
            SignPassedScreen(
                SignPassedState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), cameraOn = true), text,
                onClose = on("onClose"), onNext = on("onNext"), onSkip = on("onSkip"),
            )
        },
    ),
)
