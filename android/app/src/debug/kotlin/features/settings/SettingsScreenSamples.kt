package ph.fslquest.app.features.settings

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Lang
import ph.fslquest.data.Text

private fun sample(mockup: String, state: SettingsState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    SettingsScreen(
        state, text,
        onLang = { on("onLang")() }, onTeacher = { on("onTeacher")() }, onAccount = on("onAccount"), onLogin = on("onLogin"),
        onPrivacy = on("onPrivacy"), onCreateClass = on("onCreateClass"), onNotNow = on("onNotNow"),
        onHome = on("onHome"), onPractice = on("onPractice"), onProgress = on("onProgress"),
    )
}

private val loggedIn = SettingsState(Lang.EN, Backup.BACKED_UP, name = "Ana Reyes")
private val tabs = mapOf("onHome" to "scr-09b", "onPractice" to "scr-36", "onProgress" to "scr-35a")
// A signed-in user reads the notice read-only (scr-03-read); the guest (scr-38b) gets the sign-up version (OS-15).
private val none = mapOf(
    "onLang" to null, "onTeacher" to null, "onAccount" to null, "onLogin" to null, "onPrivacy" to "scr-03-read",
    "onCreateClass" to null, "onNotNow" to null,
)

/** The gallery's sample states of SCR-38 and SCR-70 (never in a release build). The name is a sample. */
val settingsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-38a", loggedIn, none + tabs + mapOf("onTeacher" to "scr-70", "onAccount" to "scr-39a")),
        sample(
            mockup = "scr-38b", SettingsState(Lang.FIL, Backup.ON_PHONE),
            none + mapOf("onLogin" to "scr-03", "onPrivacy" to "scr-03", "onHome" to "scr-09a", "onPractice" to "scr-36b", "onProgress" to "scr-35b"),
        ),
        // S2 has no account: no Log in button; the Privacy notice row opens the read-only notice (audit answer 3).
        sample(
            mockup = "scr-38-guest-no-login", SettingsState(Lang.EN, Backup.ON_PHONE, accounts = false),
            none + mapOf("onHome" to "scr-09a", "onPractice" to "scr-36b", "onProgress" to "scr-35b"),
        ),
        // SCR-70: teacher mode just switched on. "Create your first class" opens SCR-72 (UB-55 on Android).
        sample(
            mockup = "scr-70", loggedIn.copy(teacher = true, tip = true),
            none + tabs + mapOf("onTeacher" to "scr-38a", "onAccount" to "scr-39a", "onCreateClass" to "scr-72a", "onNotNow" to "scr-38a"),
        ),
    ),
)
