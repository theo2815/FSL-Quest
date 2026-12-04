package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKeys

private val pickLeads = mapOf("onBack" to "scr-73b", "onPick" to null, "onType" to null, "onNext" to "scr-83a")

private fun sample(mockup: String, state: ExamPickState, leads: Map<String, String?> = pickLeads) = Sample(mockup, leads) { text, on ->
    ExamPickScreen(state, text, onBack = on("onBack"), onPick = { _, _ -> on("onPick")() }, onType = { _, _ -> on("onType")() }, onNext = { on("onNext")() })
}

// The exam name and which letters are on the camera list are samples.
private val alphabet = ExamCourse(
    CourseId.ALPHABET,
    listOf(TextKeys.tr_a, TextKeys.tr_b, TextKeys.tr_c, TextKeys.tr_d, TextKeys.tr_e).map { ExamSign(it, camera = true) } +
        listOf(TextKeys.tr_j, TextKeys.tr_z).map { ExamSign(it, camera = false) },
)

/** The gallery's sample states of SCR-82 (never in a release build). */
val examPickScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-82a", ExamPickState(
            "Alphabet Check 2", listOf(alphabet),
            listOf(TextKeys.tr_a, TextKeys.tr_b, TextKeys.tr_c, TextKeys.tr_d, TextKeys.tr_e, TextKeys.tr_j), ExamType.entries,
        )),
        sample(mockup = "scr-82b", ExamPickState("", listOf(alphabet), emptyList(), ExamType.entries), pickLeads + ("onNext" to null)),
        sample(mockup = "scr-82c", ExamPickState("Moving letters", listOf(alphabet), listOf(TextKeys.tr_j, TextKeys.tr_z), listOf(ExamType.WATCH_PICK))),
    ),
)
