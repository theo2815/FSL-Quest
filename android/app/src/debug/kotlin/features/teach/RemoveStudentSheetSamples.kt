package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private fun sample(mockup: String, state: RemoveStudentState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { RemoveStudentSheet(state, text, onKeep = on("onKeep"), onRemove = on("onRemove")) }
    }
}

/** The gallery's sample states of SCR-76 (never in a release build), drawn open in place. The name is a sample. */
val removeStudentSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-76a", RemoveStudentState("Jun Perez"), mapOf("onKeep" to "scr-75a", "onRemove" to "scr-75a")),
        sample(mockup = "scr-76b", RemoveStudentState("Jun Perez", offline = true), mapOf("onKeep" to "scr-75a", "onRemove" to null)),
    ),
)
