package ph.fslquest.app.features.account

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text

private fun sample(mockup: String, status: PrivacyStatus, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    PrivacyNoticeScreen(
        PrivacyNoticeState(status), text,
        onBack = on("onBack"), onAgree = on("onAgree"), onNotNow = on("onNotNow"), onTryAgain = on("onTryAgain"), onGuest = on("onGuest"),
    )
}

/** The gallery's sample states of SCR-03 (never in a release build). The Google sign-in is the system's own screen, so
 *  "I agree" and a retry that works lead to SCR-04. */
val privacyNoticeScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-03", PrivacyStatus.READY,
            mapOf("onBack" to "scr-02", "onAgree" to "scr-04", "onNotNow" to "scr-02", "onTryAgain" to null, "onGuest" to null),
        ),
        sample(
            mockup = "scr-03-offline", PrivacyStatus.OFFLINE,
            mapOf("onBack" to "scr-02", "onAgree" to null, "onNotNow" to null, "onTryAgain" to "scr-03", "onGuest" to "scr-09a"),
        ),
        sample(
            mockup = "scr-03-error", PrivacyStatus.FAILED,
            mapOf("onBack" to "scr-02", "onAgree" to null, "onNotNow" to "scr-02", "onTryAgain" to "scr-04", "onGuest" to null),
        ),
        // Opened from the Privacy notice row by a signed-in user (Settings or Account); Back returns to Settings.
        sample(
            mockup = "scr-03-read", PrivacyStatus.READ,
            mapOf("onBack" to "scr-38a", "onAgree" to null, "onNotNow" to null, "onTryAgain" to null, "onGuest" to null),
        ),
    ),
)
