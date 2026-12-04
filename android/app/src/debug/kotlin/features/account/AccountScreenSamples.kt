package ph.fslquest.app.features.account

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text

private fun sample(mockup: String, state: AccountState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    AccountScreen(
        state, text,
        onBack = on("onBack"), onSaveName = { _, _ -> on("onSaveName")() }, onLogOut = on("onLogOut"), onPrivacy = on("onPrivacy"),
        onDelete = on("onDelete"), onHome = on("onHome"), onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

private val tabs = mapOf("onHome" to "scr-09b", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a")

/** The gallery's sample states of SCR-39, the account page (never in a release build). The name is a sample. */
val accountScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-39a", AccountState("Ana", "Reyes"),
            tabs + mapOf("onBack" to "scr-38a", "onSaveName" to null, "onLogOut" to "scr-39b", "onPrivacy" to "scr-03-read", "onDelete" to "scr-39d"),
        ),
        sample(
            mockup = "scr-39e", AccountState("Ana", "Reyes", offline = true, waiting = true),
            tabs + mapOf("onBack" to "scr-38a", "onSaveName" to null, "onLogOut" to "scr-39c", "onPrivacy" to "scr-03-read", "onDelete" to null),
        ),
    ),
)
