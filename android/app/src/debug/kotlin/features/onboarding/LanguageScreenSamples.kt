package ph.fslquest.app.features.onboarding

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

/** The gallery's sample states of SCR-01 (never in a release build). */
val languageScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(Sample(mockup = "scr-01", leads = mapOf("onPick" to "scr-02")) { text, on -> LanguageScreen(text, onPick = { on("onPick")() }) }),
)
