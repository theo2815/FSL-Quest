package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The class, the work, the names, the results and the time are samples. Jun Perez's skipped camera item is the one
// SCR-89a lists, so "1 Skipped (camera)" opens it.
private val work = listOf(WorkName("Greetings"), WorkName(lesson = PublicLesson(CourseId.EVERYDAY, 3)), WorkName("Alphabet Check 1"))
private val students = listOf(
    ProgressStudent("Ana Reyes", listOf(LessonResult.COMPLETED, LessonResult.NOT_STARTED, BestResult(8, 10))),
    ProgressStudent("Bea Mendoza", listOf(LessonResult.MASTERED, LessonResult.COMPLETED, BestResult(9, 10))),
    ProgressStudent("Jun Perez", listOf(LessonResult.IN_PROGRESS, LessonResult.NOT_STARTED, BestResult(7, 10, skipped = 1))),
    ProgressStudent("Leo Diaz", listOf(LessonResult.NOT_STARTED, LessonResult.NOT_STARTED, LessonResult.NOT_STARTED)),
    ProgressStudent("Maria Santos", listOf(LessonResult.MASTERED, LessonResult.IN_PROGRESS, BestResult(10, 10))),
)
private val page = ClassProgressState("Grade 9 FSL Club", ProgressStatus.READY, work, students)

private val leads = mapOf(
    "onBack" to "scr-71a", "onExamResults" to "scr-88a", "onFlags" to "scr-89a", "onSkipped" to "scr-89a", "onExport" to "scr-92a",
    "onWork" to "scr-73b", "onStudents" to "scr-75a", "onClassSettings" to "scr-91a", "onPractice" to "scr-36",
    "onProgress" to "scr-35a", "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: ClassProgressState) = Sample(mockup, leads) { text, on ->
    ClassProgressScreen(
        state, text, onBack = on("onBack"), onExamResults = on("onExamResults"), onFlags = on("onFlags"),
        onSkipped = { _, _ -> on("onSkipped")() }, onExport = on("onExport"), onWork = on("onWork"), onStudents = on("onStudents"),
        onClassSettings = on("onClassSettings"), onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-87 (never in a release build). */
val classProgressScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-87a", page),
        sample(mockup = "scr-87b", page.copy(status = ProgressStatus.NONE, students = emptyList())),
        sample(mockup = "scr-87c", page.copy(status = ProgressStatus.LOADING, students = emptyList())),
        sample(mockup = "scr-87d", page.copy(status = ProgressStatus.OFFLINE, saved = "Dec 9, 4:12 PM")),
    ),
)
