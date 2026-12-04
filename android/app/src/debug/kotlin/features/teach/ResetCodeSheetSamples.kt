package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-74's reset confirm (never in a release build), drawn open in place. */
val resetCodeSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-74b", leads = mapOf("onKeep" to "scr-74a", "onReset" to "scr-74a")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) {
                AppFrame { ResetCodeSheet(text, onKeep = on("onKeep"), onReset = on("onReset")) }
            }
        },
    ),
)
