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

private const val item = "Alphabet Check 1 · item 5 · Sign Check: C"
private val itemLeads = mapOf("onKeep" to "scr-88b", "onConfirm" to "scr-88b")

/**
 * The gallery's sample states of the row-button confirms (never in a release build), drawn open in place. The name is a
 * sample, and so are the student and the item.
 */
val confirmSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-79d", ConfirmState(ConfirmKind.UNPUBLISH, "Greetings"), mapOf("onKeep" to "scr-79b", "onConfirm" to "scr-73b")),
        sample(mockup = "scr-88e", ConfirmState(ConfirmKind.EXCUSE, "Jun Perez", item), itemLeads),
        sample(mockup = "scr-88f", ConfirmState(ConfirmKind.REDO, "Jun Perez", item), itemLeads),
    ),
)
