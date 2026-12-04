package ph.fslquest.app.features.account

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-39's delete confirm (never in a release build), drawn open in place so the checks
 *  and the pictures see it. */
val deleteAccountSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-39d", leads = mapOf("onKeep" to "scr-39a", "onDelete" to "scr-01")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) { AppFrame { DeleteAccountSheet(text, on("onKeep"), on("onDelete")) } }
        },
    ),
)
