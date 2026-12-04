package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The class, the code, the work and the dates are samples.
private val page = TeachClassState("Grade 9 FSL Club", "HX7RP3", work = emptyList())
private val work = listOf(
    TeachWork(TeachKind.LESSON, TeachStatus.PUBLISHED, "Greetings", date = "Dec 5", done = Done(3, 5), due = Due.OVERDUE),
    TeachWork(TeachKind.LESSON, TeachStatus.DRAFT, "Colors"),
    TeachWork(TeachKind.ASSIGNED, TeachStatus.ASSIGNED, lesson = PublicLesson(CourseId.EVERYDAY, 3), date = "Dec 6", done = Done(1, 5), due = Due.DUE_SOON),
    TeachWork(TeachKind.EXAM, TeachStatus.NOT_OPEN, "Alphabet Check 1", date = "Dec 8, 9:00 AM"),
)

private val classLeads = mapOf(
    "onBack" to "scr-71a", "onCopy" to null, "onCodeTools" to "scr-74a", "onOpenWork" to null, "onNewLesson" to "scr-78a",
    "onAssign" to "scr-81a", "onNewExam" to "scr-82a", "onExport" to "scr-92a", "onStudents" to "scr-75a",
    "onResults" to "scr-87a", "onClassSettings" to "scr-91a", "onPractice" to "scr-36", "onProgress" to "scr-35a",
    "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: TeachClassState, leads: Map<String, String?> = classLeads) = Sample(mockup, leads) { text, on ->
    TeachClassScreen(
        state, text, onBack = on("onBack"), onCopy = on("onCopy"), onCodeTools = on("onCodeTools"), onOpenWork = { on("onOpenWork")() },
        onNewLesson = on("onNewLesson"), onAssign = on("onAssign"), onNewExam = on("onNewExam"), onExport = on("onExport"),
        onStudents = on("onStudents"), onResults = on("onResults"), onClassSettings = on("onClassSettings"),
        onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-73 (never in a release build). */
val teachClassScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-73a", page, classLeads + ("onStudents" to "scr-75b")),
        sample(mockup = "scr-73b", page.copy(work = work)),
        sample(mockup = "scr-73c", page.copy(work = work, offline = true), classLeads + ("onCodeTools" to "scr-74d")),
    ),
)
