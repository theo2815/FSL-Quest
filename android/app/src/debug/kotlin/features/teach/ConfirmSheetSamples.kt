package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private fun sample(mockup: String, state: ConfirmState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { ConfirmSheet(state, text, onKeep = on("onKeep"), onConfirm = on("onConfirm")) }
    }
}

/**
 * The gallery's sample states of the row-button confirms (never in a release build), drawn open in place. The name is a
 * sample. The exam item confirms (scr-88e, scr-88f) come with SCR-88.
 */
val confirmSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-79d", ConfirmState(ConfirmKind.UNPUBLISH, "Greetings"), mapOf("onKeep" to "scr-79b", "onConfirm" to "scr-73b")),
    ),
)
