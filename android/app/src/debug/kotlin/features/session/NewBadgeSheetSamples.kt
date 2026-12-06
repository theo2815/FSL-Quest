package ph.fslquest.app.features.session

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample state of SCR-25 (never in a release build), drawn open in place so the checks and the pictures
 *  see it. The badge is a sample. */
val newBadgeSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-25", leads = mapOf("onOk" to "scr-24a")) { text: Text, on: On ->
            CompositionLocalProvider(LocalSheetInPlace provides true) {
                AppFrame { NewBadgeSheet(NewBadgeState(listOf(BadgeLine(text.t(TextKeys.badge_first), text.t(TextKeys.badge_first_rule)))), text, onOk = on("onOk")) }
            }
        },
    ),
)
