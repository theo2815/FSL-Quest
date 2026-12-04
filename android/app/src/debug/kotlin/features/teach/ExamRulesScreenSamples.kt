package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.LocalSheetInPlace

private val rulesLeads = mapOf("onBack" to "scr-82a", "onPublish" to "scr-73b", "onSave" to null, "onCancelExam" to null)

private fun sample(mockup: String, state: ExamRulesState, leads: Map<String, String?> = rulesLeads) = Sample(mockup, leads) { text, on ->
    // The recap sheet of scr-83e draws in place, so the checks and the pictures see it.
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        ExamRulesScreen(state, text, onBack = on("onBack"), onPublish = { on("onPublish")() }, onSave = { on("onSave")() }, onCancelExam = on("onCancelExam"))
    }
}

// The exam, the dates, the times and the numbers are samples.
private val rules = ExamRulesState(
    RulesStatus.NEW, limit = "20", opens = When("2026-12-10", "09:00"), closes = When("2026-12-10", "17:00"), attempts = "2",
    shuffle = true, title = "Alphabet Check 2", signs = listOf(TextKeys.tr_a, TextKeys.tr_b, TextKeys.tr_c, TextKeys.tr_d, TextKeys.tr_e, TextKeys.tr_j),
)

/** The gallery's sample states of SCR-83 (never in a release build). */
val examRulesScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-83a", rules),
        sample(mockup = "scr-83b", rules.copy(status = RulesStatus.CLOSE_BEFORE_OPEN, closes = When("2026-12-09", "17:00")), rulesLeads + ("onPublish" to null)),
        sample(mockup = "scr-83c", rules.copy(
            status = RulesStatus.OPEN, opens = When("2026-12-08", "09:00"), closes = When("2026-12-08", "17:00"), title = "Alphabet Check 1",
            closesAt = "Dec 8, 5:00 PM", types = ExamType.entries,
        ), rulesLeads + mapOf("onBack" to null, "onSave" to "scr-88a", "onCancelExam" to "scr-84a")),
        sample(mockup = "scr-83d", rules.copy(status = RulesStatus.OFFLINE), rulesLeads + ("onPublish" to null)),
        // The recap after a tap on Publish. The exam is open 15 minutes, less than its 20-minute limit, so it warns.
        sample(mockup = "scr-83e", rules.copy(closes = When("2026-12-10", "09:15"), recap = true)),
    ),
)
