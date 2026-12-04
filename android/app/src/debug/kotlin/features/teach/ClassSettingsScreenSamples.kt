package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private val settingsLeads = mapOf(
    "onBack" to "scr-71a", "onLeaderboard" to "scr-91b", "onOpenLeaderboard" to "scr-59a", "onCodeTools" to "scr-74a",
    "onWork" to "scr-73b", "onStudents" to "scr-75a", "onResults" to "scr-87a", "onPractice" to "scr-36",
    "onProgress" to "scr-35a", "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: ClassSettingsState, leads: Map<String, String?> = settingsLeads) = Sample(mockup, leads) { text, on ->
    ClassSettingsScreen(
        state, text, onBack = on("onBack"), onLeaderboard = { on("onLeaderboard")() }, onOpenLeaderboard = on("onOpenLeaderboard"),
        onCodeTools = on("onCodeTools"), onWork = on("onWork"), onStudents = on("onStudents"), onResults = on("onResults"),
        onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-91 (never in a release build). The class is a sample. */
val classSettingsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-91a", ClassSettingsState("Grade 9 FSL Club")),
        sample(mockup = "scr-91b", ClassSettingsState("Grade 9 FSL Club", leaderboard = false), settingsLeads + ("onLeaderboard" to "scr-91a")),
    ),
)
