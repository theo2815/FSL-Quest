package ph.fslquest.app.features.certificate

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-32 (never in a release build). The name and the date are samples. */
val certificateScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-32", leads = mapOf("onClose" to "scr-09a", "onContinue" to "scr-09a")) { text: Text, on: On ->
            CertificateScreen(
                CertificateState(TextKeys.fq_name, name = "Ana Reyes", card = text.t(TextKeys.course_alphabet), covered = text.t(TextKeys.cert_covered), date = "29 November 2026"),
                text, onClose = on("onClose"), onContinue = on("onContinue"),
            )
        },
    ),
)
