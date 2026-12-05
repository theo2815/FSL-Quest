package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val detailsLeads = mapOf(
    "onBack" to "scr-78a", "onMove" to null, "onPublish" to "scr-73b", "onSaveDraft" to "scr-73b", "onSave" to "scr-73b", "onUnpublish" to "scr-79d",
)

// The lesson name, the note and the date are samples.
private val greetings = listOf("sign-hello" to TextKeys.sg_hello, "sign-morning" to TextKeys.sg_morning, "sign-thanks" to TextKeys.s12b_word, "sign-bye" to TextKeys.sg_bye)
private fun Text.lesson() = LessonDetailsState(
    LessonStatus.NEW,
    name = "Greetings",
    signs = greetings.map { (id, key) -> sampleSign(id, key) },
    note = "Practise these 4 signs before our class on Friday.",
    due = "2026-12-05",
)

private fun sample(mockup: String, state: (Text) -> LessonDetailsState, leads: Map<String, String?> = detailsLeads) = Sample(mockup, leads) { text, on ->
    LessonDetailsScreen(
        state(text), text, onBack = on("onBack"), onMove = { _, _ -> on("onMove")() }, onPublish = { on("onPublish")() },
        onSaveDraft = { on("onSaveDraft")() }, onSave = { on("onSave")() }, onUnpublish = on("onUnpublish"),
    )
}

/** The gallery's sample states of SCR-79 (never in a release build). */
val lessonDetailsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-79a", { it.lesson() }),
        sample(mockup = "scr-79b", { it.lesson().copy(status = LessonStatus.PUBLISHED, results = 3) }, detailsLeads + ("onBack" to "scr-73b")),
        sample(mockup = "scr-79c", { it.lesson().copy(status = LessonStatus.OFFLINE) }, detailsLeads + mapOf("onPublish" to null, "onSaveDraft" to null)),
    ),
)
