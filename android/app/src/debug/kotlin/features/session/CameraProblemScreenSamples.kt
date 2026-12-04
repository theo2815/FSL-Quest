package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, problem: CameraProblem) =
    Sample(mockup, mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-16", "onSkip" to "scr-23")) { text: Text, on: On ->
        CameraProblemScreen(
            CameraProblemState(Header(TextKeys.s10_l1, cameraOff = true), problem), text,
            onClose = on("onClose"), onTryAgain = on("onTryAgain"), onSkip = on("onSkip"),
        )
    }

/** The gallery's sample states of SCR-17 (never in a release build). */
val cameraProblemScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-17a", CameraProblem.REFUSED),
        sample(mockup = "scr-17b", CameraProblem.MISSING),
    ),
)
