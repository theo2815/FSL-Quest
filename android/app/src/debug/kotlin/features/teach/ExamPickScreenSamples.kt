package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.SignId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val pickLeads = mapOf("onBack" to "scr-73b", "onPick" to null, "onType" to null, "onNext" to "scr-83a")

private fun sample(mockup: String, state: (Text) -> ExamPickState, leads: Map<String, String?> = pickLeads) = Sample(mockup, leads) { text, on ->
    ExamPickScreen(state(text), text, onBack = on("onBack"), onPick = { _, _ -> on("onPick")() }, onType = { _, _ -> on("onType")() }, onNext = { on("onNext")() })
}

// The exam name and which letters are on the camera list are samples.
private val onCamera = listOf("sign-a" to TextKeys.tr_a, "sign-b" to TextKeys.tr_b, "sign-c" to TextKeys.tr_c, "sign-d" to TextKeys.tr_d, "sign-e" to TextKeys.tr_e)
private val offCamera = listOf("sign-j" to TextKeys.tr_j, "sign-z" to TextKeys.tr_z)
private fun Text.alphabet() = ExamCourse(
    CourseId.ALPHABET,
    onCamera.map { (id, key) -> ExamSign(SignId(id), t(key), camera = true) } + offCamera.map { (id, key) -> ExamSign(SignId(id), t(key), camera = false) },
)
private fun ids(vararg v: String) = v.map(::SignId)

/** The gallery's sample states of SCR-82 (never in a release build). */
val examPickScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-82a", {
            ExamPickState("Alphabet Check 2", listOf(it.alphabet()), ids("sign-a", "sign-b", "sign-c", "sign-d", "sign-e", "sign-j"), ExamType.entries)
        }),
        sample(mockup = "scr-82b", { ExamPickState("", listOf(it.alphabet()), emptyList(), ExamType.entries) }, pickLeads + ("onNext" to null)),
        sample(mockup = "scr-82c", { ExamPickState("Moving letters", listOf(it.alphabet()), ids("sign-j", "sign-z"), listOf(ExamType.WATCH_PICK)) }),
    ),
)
