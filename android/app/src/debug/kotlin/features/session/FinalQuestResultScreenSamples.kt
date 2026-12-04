package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: FinalQuestResultState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    FinalQuestResultScreen(
        state, text, onClose = on("onClose"), onCertificate = on("onCertificate"), onTryAgain = on("onTryAgain"), onReview = on("onReview"), onMap = on("onMap"),
    )
}

private val header = Header(TextKeys.fq_name, run = Run.FINAL)

/** The gallery's sample states of SCR-31 (never in a release build). The counts, points and badge are samples.
 *  "Review my mistakes" leads to Practice (SCR-36), which UB-42 builds. */
val finalQuestResultScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-31a",
            FinalQuestResultState(header, passed = true, Count(18, 20), need = 16, points = 200, badge = BadgeRule(TextKeys.badge_alpha, TextKeys.badge_alpha_rule)),
            mapOf("onClose" to "scr-10b", "onCertificate" to "scr-32", "onTryAgain" to null, "onReview" to null, "onMap" to null),
        ),
        sample(
            mockup = "scr-31b",
            FinalQuestResultState(header, passed = false, Count(14, 20), need = 16, skipped = 2),
            mapOf("onClose" to "scr-10b", "onCertificate" to null, "onTryAgain" to "scr-29a", "onReview" to null, "onMap" to "scr-10b"),
        ),
    ),
)
