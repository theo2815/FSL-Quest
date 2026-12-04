package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-16 (never in a release build). */
val cameraPermissionScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-16", leads = mapOf("onClose" to "scr-10a", "onTurnOn" to "scr-18a", "onSkip" to "scr-23")) { text: Text, on: On ->
            CameraPermissionScreen(CameraPermissionState(Header(TextKeys.s10_l1, part = 2)), text, onClose = on("onClose"), onTurnOn = on("onTurnOn"), onSkip = on("onSkip"))
        },
    ),
)
