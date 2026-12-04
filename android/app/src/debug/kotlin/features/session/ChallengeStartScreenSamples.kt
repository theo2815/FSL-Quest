package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-26 (never in a release build). The item count is a sample. */
val challengeStartScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-26", leads = mapOf("onClose" to "scr-10b", "onStart" to "scr-27a")) { text: Text, on: On ->
            ChallengeStartScreen(ChallengeStartState(Header(TextKeys.s10_challenge, run = Run.CHALLENGE), items = 10), text, onClose = on("onClose"), onStart = on("onStart"))
        },
    ),
)
