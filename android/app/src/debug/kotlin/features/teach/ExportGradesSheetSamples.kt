package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private fun sample(mockup: String, state: ExportGradesState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { ExportGradesSheet(state, text, onDownload = on("onDownload"), onCancel = on("onCancel")) }
    }
}

/**
 * The gallery's sample states of SCR-92 (never in a release build), drawn open in place. It is opened from the class
 * page or the class progress; a download goes back to the class progress. The file name is a sample.
 */
val exportGradesSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-92a", ExportGradesState(ExportStatus.READY, "Grade 9 FSL Club grades.xlsx"), mapOf("onDownload" to "scr-87a", "onCancel" to "scr-73b")),
        sample(mockup = "scr-92b", ExportGradesState(ExportStatus.NO_STUDENTS), mapOf("onDownload" to null, "onCancel" to "scr-75b")),
        sample(mockup = "scr-92c", ExportGradesState(ExportStatus.OFFLINE), mapOf("onDownload" to null, "onCancel" to "scr-73c")),
    ),
)
