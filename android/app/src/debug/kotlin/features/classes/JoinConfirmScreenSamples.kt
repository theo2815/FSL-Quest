package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

/** The gallery's sample state of SCR-51 (never in a release build). The class and the teacher are samples. */
val joinConfirmScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-51", leads = mapOf("onBack" to "scr-50a", "onJoin" to "scr-53a", "onCancel" to "scr-52")) { text, on ->
            JoinConfirmScreen(
                JoinConfirmState("Grade 9 FSL Club", "Ms. Lea Cruz"), text,
                onBack = on("onBack"), onJoin = on("onJoin"), onCancel = on("onCancel"),
            )
        },
    ),
)
