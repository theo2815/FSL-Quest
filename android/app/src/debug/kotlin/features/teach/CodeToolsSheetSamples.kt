package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private val base = mapOf("onCopy" to null, "onSwitch" to null, "onReset" to "scr-74b", "onDone" to "scr-73b")

private fun sample(mockup: String, state: CodeToolsState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { CodeToolsSheet(state, text, onCopy = on("onCopy"), onSwitch = { on("onSwitch")() }, onReset = on("onReset"), onDone = on("onDone")) }
    }
}

/** The gallery's sample states of SCR-74's tools (never in a release build), drawn open in place. The code is a sample. */
val codeToolsSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-74a", CodeToolsState("HX7RP3"), base + ("onSwitch" to "scr-74c")),
        sample(mockup = "scr-74c", CodeToolsState("HX7RP3", codeOn = false), base + ("onSwitch" to "scr-74a")),
        sample(mockup = "scr-74d", CodeToolsState("HX7RP3", offline = true), base + ("onReset" to null)),
    ),
)
