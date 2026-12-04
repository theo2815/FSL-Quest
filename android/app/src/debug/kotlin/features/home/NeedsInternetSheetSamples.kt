package ph.fslquest.app.features.home

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-40 (never in a release build), drawn open in place so the checks and the pictures see it. */
val needsInternetSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-40", leads = mapOf("onOk" to "scr-09a")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) { AppFrame { NeedsInternetSheet(text, onOk = on("onOk")) } }
        },
    ),
)
