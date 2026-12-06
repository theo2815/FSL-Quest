package ph.fslquest.app.features.certificate

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, offline: Boolean, leads: Map<String, String?>, accounts: Boolean = true) = Sample(mockup, leads) { text: Text, on: On ->
    CertificateNeedsAccountScreen(CertificateNeedsAccountState(TextKeys.fq_name, offline, accounts), text, onClose = on("onClose"), onSignUp = on("onSignUp"), onNotNow = on("onNotNow"))
}

/** The gallery's sample states of SCR-33 (never in a release build). */
val certificateNeedsAccountScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-33a", offline = false, mapOf("onClose" to "scr-09a", "onSignUp" to "scr-03", "onNotNow" to "scr-09a")),
        sample(mockup = "scr-33b", offline = true, mapOf("onClose" to "scr-09a", "onSignUp" to null, "onNotNow" to "scr-09a")),
        // S2 has no account: no line asks for one, and "Not now" is the one main button (audit answer 3; s2-19-fix).
        sample(mockup = "scr-33-no-signup", offline = false, mapOf("onClose" to "scr-09a", "onSignUp" to null, "onNotNow" to "scr-09a"), accounts = false),
    ),
)
