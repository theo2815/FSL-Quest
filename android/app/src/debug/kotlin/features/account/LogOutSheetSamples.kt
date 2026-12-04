package ph.fslquest.app.features.account

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

/** The gallery's sample states of SCR-39's log out confirm (never in a release build), drawn open in place so the
 *  checks and the pictures see them. */
val logOutSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-39b", leads = mapOf("onLogOut" to "scr-02", "onStay" to "scr-39a")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) { AppFrame { LogOutSheet(LogOutState(0), text, on("onLogOut"), on("onStay")) } }
        },
        Sample(mockup = "scr-39c", leads = mapOf("onLogOut" to "scr-02", "onStay" to "scr-39e")) { text, on ->
            CompositionLocalProvider(LocalSheetInPlace provides true) { AppFrame { LogOutSheet(LogOutState(2), text, on("onLogOut"), on("onStay")) } }
        },
    ),
)
