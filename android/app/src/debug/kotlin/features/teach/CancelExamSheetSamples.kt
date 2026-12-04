package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private fun sample(mockup: String, state: CancelExamState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { CancelExamSheet(state, text, onKeep = on("onKeep"), onCancelExam = on("onCancelExam")) }
    }
}

/** The gallery's sample states of SCR-84 (never in a release build), drawn open in place. The exam name is a sample. */
val cancelExamSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-84a", CancelExamState("Alphabet Check 1", counts = Taking(3, 2)), mapOf("onKeep" to "scr-83c", "onCancelExam" to "scr-88a")),
        sample(mockup = "scr-84b", CancelExamState("Alphabet Check 1", offline = true), mapOf("onKeep" to "scr-83c", "onCancelExam" to null)),
    ),
)
