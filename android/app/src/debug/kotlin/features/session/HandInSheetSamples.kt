package ph.fslquest.app.features.session

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-56h, the hand-in confirm (never in a release build), drawn open in place so the
 *  checks and the pictures see it. The counts are samples. */
val handInSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-56h", leads = mapOf("onStay" to "scr-56a", "onHandIn" to "scr-57a")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) { AppFrame { HandInSheet(HandInState(3, 10), text, on("onStay"), on("onHandIn")) } }
        },
    ),
)
