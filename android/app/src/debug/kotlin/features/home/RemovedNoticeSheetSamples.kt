package ph.fslquest.app.features.home

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-66 (never in a release build), drawn open in place. The class name is a sample. */
val removedNoticeSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-66", leads = mapOf("onOk" to "scr-09b", "onJoin" to "scr-50a")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) {
                AppFrame { RemovedNoticeSheet(RemovedNoticeState("Grade 9 FSL Club"), text, onOk = on("onOk"), onJoin = on("onJoin")) }
            }
        },
    ),
)
