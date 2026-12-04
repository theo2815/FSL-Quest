package ph.fslquest.app.features.account

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

/** The gallery's sample states of SCR-04 (never in a release build). */
val checkNameScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-04", leads = mapOf("onSave" to "scr-09b")) { text, on ->
            CheckNameScreen(CheckNameState("Ana", "Reyes", backedUp = true, left = false), text, onSave = { _, _ -> on("onSave")() })
        },
        Sample(mockup = "scr-04-error", leads = mapOf("onSave" to "scr-09b")) { text, on ->
            CheckNameScreen(CheckNameState("", "Reyes", backedUp = false, left = true), text, onSave = { _, _ -> on("onSave")() })
        },
    ),
)
