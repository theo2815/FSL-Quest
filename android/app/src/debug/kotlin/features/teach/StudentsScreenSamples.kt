package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The class, the code, the names and the dates are samples.
private val page = StudentsState("Grade 9 FSL Club", "HX7RP3", work = 5, students = emptyList())

private val studentLeads = mapOf(
    "onBack" to "scr-71a", "onCopy" to null, "onRemove" to "scr-76a", "onWork" to "scr-73b", "onResults" to "scr-87a",
    "onClassSettings" to "scr-91a", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: StudentsState, leads: Map<String, String?> = studentLeads) = Sample(mockup, leads) { text, on ->
    StudentsScreen(
        state, text, onBack = on("onBack"), onCopy = on("onCopy"), onRemove = { on("onRemove")() }, onWork = on("onWork"),
        onResults = on("onResults"), onClassSettings = on("onClassSettings"), onPractice = on("onPractice"),
        onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-75 (never in a release build). */
val studentsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-75a", page.copy(students = listOf(
            Student("Ana Reyes", "Nov 20", 5),
            Student("Bea Mendoza", "Nov 20", 3),
            Student("Jun Perez", "Nov 21", 4),
            Student("Leo Diaz", "Nov 24", 0),
            Student("Maria Santos", "Nov 27", 2),
        ))),
        sample(mockup = "scr-75b", page, studentLeads + ("onWork" to "scr-73a")),
    ),
)
