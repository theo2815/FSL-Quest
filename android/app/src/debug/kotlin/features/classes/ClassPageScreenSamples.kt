package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The class, its work and the dates are samples.
private val page = ClassPageState("Grade 9 FSL Club", "Ms. Lea Cruz", work = emptyList())
private val greetings = ClassWork(WorkKind.LESSON, WorkStatus.NOT_STARTED, "Dec 5", "Greetings")
private val exam = ClassWork(WorkKind.EXAM, WorkStatus.NOT_OPEN, "Dec 8, 9:00 AM", "Alphabet Check 1")

private val leads = mapOf(
    "onBack" to "scr-52", "onOpenWork" to "scr-54a", "onLeaderboard" to "scr-59a", "onResults" to "scr-61a",
    "onLeave" to "scr-63a", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a",
)

private fun sample(mockup: String, state: ClassPageState) = Sample(mockup, leads) { text, on ->
    ClassPageScreen(
        state, text, onBack = on("onBack"), onOpenWork = { on("onOpenWork")() }, onLeaderboard = on("onLeaderboard"),
        onResults = on("onResults"), onLeave = on("onLeave"), onPractice = on("onPractice"), onProgress = on("onProgress"),
        onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-53 (never in a release build). */
val classPageScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-53a", page.copy(work = listOf(
            greetings,
            ClassWork(WorkKind.ASSIGNED, WorkStatus.NOT_STARTED, "Dec 6", lesson = PublicLesson(CourseId.EVERYDAY, 3)),
            exam,
            ClassWork(WorkKind.LESSON, WorkStatus.LATE, "Nov 30", "Colors"),
            ClassWork(WorkKind.LESSON, WorkStatus.COMPLETED, "Nov 28", "Numbers 1 to 10"),
        ))),
        sample(mockup = "scr-53b", page),
        sample(mockup = "scr-53c", page.copy(offline = true, downloaded = false, work = listOf(greetings, exam))),
    ),
)
