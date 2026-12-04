package ph.fslquest.app.features.classes

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-63 (never in a release build), drawn open in place. The class name is a sample. */
val leaveClassSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-63a", leads = mapOf("onStay" to "scr-53a", "onLeave" to "scr-09b")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) {
                AppFrame { LeaveClassSheet(LeaveClassState("Grade 9 FSL Club"), text, onStay = on("onStay"), onLeave = on("onLeave")) }
            }
        },
    ),
)
