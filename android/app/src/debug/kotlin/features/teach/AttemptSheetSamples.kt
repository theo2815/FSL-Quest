package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

private val leads = mapOf("onPass" to "scr-90a", "onExcuse" to "scr-88e", "onRedo" to "scr-88f", "onDone" to "scr-88a")

private fun sample(mockup: String, state: (Text) -> AttemptState) = Sample(mockup, leads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { AttemptSheet(state(text), text, onPass = { on("onPass")() }, onExcuse = { on("onExcuse")() }, onRedo = { on("onRedo")() }, onDone = on("onDone")) }
    }
}

/** The gallery's sample states of SCR-88's attempt sheet (never in a release build), drawn open in place. The names, the results, the devices and the times are samples. */
val attemptSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-88b", { AttemptState.One(
            "Jun Perez", n = 1, allowed = 2, result = BestResult(7, 10), started = "Dec 8, 4:40 PM", ended = "Dec 8, 5:00 PM",
            received = "Dec 8, 6:15 PM", late = true,
            items = listOf(AttemptItem(4, it.sampleSign("sign-a", TextKeys.tr_a), ItemStatus.NOT_PASSED), AttemptItem(5, it.sampleSign("sign-c", TextKeys.tr_c), ItemStatus.SKIPPED)),
        ) }),
        sample(mockup = "scr-88c", { AttemptState.Extra("Maria Santos", phones = 2, allowed = 2, attempts = listOf(
            DeviceAttempt("A", "Dec 8, 9:10 AM", BestResult(9, 10), Counted.COUNTED),
            DeviceAttempt("B", "Dec 8, 9:40 AM", BestResult(10, 10), Counted.BEST),
            DeviceAttempt("A", "Dec 8, 11:05 AM", BestResult(8, 10), Counted.NOT_COUNTED),
        )) }),
    ),
)
