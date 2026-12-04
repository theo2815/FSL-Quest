package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private const val CLASS = "Grade 9 FSL Club"
private const val TITLE = "Alphabet Check 1"
private val once = Count(0, 2)

private fun sample(mockup: String, state: ExamStartState, leads: Map<String, String?>) = Sample(mockup, leads) { text, on ->
    ExamStartScreen(state, text, onBack = on("onBack"), onStart = on("onStart"), onReview = on("onReview"), onCheck = on("onCheck"))
}

private fun leads(onStart: String? = null, onReview: String? = null) =
    mapOf("onBack" to "scr-53a", "onStart" to onStart, "onReview" to onReview, "onCheck" to null)

/** The gallery's sample states of SCR-55 (never in a release build). The class, the exam, its dates and its numbers are
 *  samples; a date keeps its time on one line with a no-break space. */
val examStartScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-55a", ExamStartState(CLASS, TITLE, ExamStatus.OPEN, "Dec 8, 5:00 PM", 20, 10, once), leads(onStart = "scr-56a")),
        sample(mockup = "scr-55b", ExamStartState(CLASS, TITLE, ExamStatus.NOT_OPEN, "Dec 8, 9:00 AM", 20, 10, once), leads()),
        sample(mockup = "scr-55c", ExamStartState(CLASS, TITLE, ExamStatus.NOT_DOWNLOADED, "Dec 8, 9:00 AM", 20, 10, once, offline = true), leads()),
        sample(mockup = "scr-55d", ExamStartState(CLASS, TITLE, ExamStatus.CANCELLED, "Dec 8, 9:00 AM", 20, 10, once), leads()),
        sample(
            mockup = "scr-55e", ExamStartState(CLASS, TITLE, ExamStatus.CLOSED, "Dec 8, 5:00 PM", 20, 10, Count(2, 2), best = Count(8, 10)),
            leads(onReview = "scr-58a"),
        ),
    ),
)
