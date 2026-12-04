package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The exam, the names, the results and the times are samples. One attempt and the extra attempts are the sheet's states
// (AttemptSheet, scr-88b and scr-88c).
private val leads = mapOf(
    "onBack" to "scr-87a", "onOpen" to "scr-88b", "onEditExam" to "scr-83c", "onFlags" to "scr-89a", "onWork" to "scr-73b",
    "onStudents" to "scr-75a", "onClassSettings" to "scr-91a", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: ExamResultsState) = Sample(mockup, leads) { text, on ->
    ExamResultsScreen(
        state, text, onBack = on("onBack"), onOpen = { on("onOpen")() }, onEditExam = on("onEditExam"), onFlags = on("onFlags"),
        onWork = on("onWork"), onStudents = on("onStudents"), onClassSettings = on("onClassSettings"), onPractice = on("onPractice"),
        onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-88 (never in a release build). */
val examResultsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-88a", ExamResultsState("Alphabet Check 1", open = true, date = "Dec 8, 5:00 PM", allowed = 2, students = listOf(
            ExamStudent("Ana Reyes", attempts = 1, best = BestResult(8, 10), skipped = 1),
            ExamStudent("Bea Mendoza", attempts = 2, best = BestResult(9, 10)),
            ExamStudent("Jun Perez", attempts = 1, best = BestResult(7, 10), late = true),
            ExamStudent("Leo Diaz", attempts = 0),
            ExamStudent("Maria Santos", attempts = 2, extra = 1, best = BestResult(10, 10)),
        ))),
        sample(mockup = "scr-88d", ExamResultsState("Alphabet Check 1", open = false, date = "Dec 8, 9:00 AM", allowed = 2, students = emptyList())),
    ),
)
