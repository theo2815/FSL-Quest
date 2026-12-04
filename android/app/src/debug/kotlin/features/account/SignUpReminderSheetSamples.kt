package ph.fslquest.app.features.account

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private val leads = mapOf("onSignUp" to "scr-03", "onNotNow" to "scr-10b")

// The sheet is drawn open in place inside a frame, as the Sheet's gallery entry, so the checks and the pictures see it.
private fun sample(mockup: String, moment: ReminderMoment) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { SignUpReminderSheet(SignUpReminderState(moment), text, onSignUp = on("onSignUp"), onNotNow = on("onNotNow")) }
    }
}

/** The gallery's sample states of SCR-07 (never in a release build). */
val signUpReminderSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-07a", ReminderMoment.LESSON),
        sample(mockup = "scr-07b", ReminderMoment.TOPIC),
        sample(mockup = "scr-07c", ReminderMoment.FINAL),
    ),
)
