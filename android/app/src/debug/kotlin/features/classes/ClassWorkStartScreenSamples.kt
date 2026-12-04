package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private val leads = mapOf("onClose" to "scr-53a", "onStart" to "scr-12a")

private fun sample(mockup: String, state: ClassWorkStartState) = Sample(mockup, leads) { text, on ->
    ClassWorkStartScreen(state, text, onClose = on("onClose"), onStart = on("onStart"))
}

/** The gallery's sample states of SCR-54 (never in a release build). The class, the lesson, the note and the dates are samples. */
val classWorkStartScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-54a", ClassWorkStartState(
            "Grade 9 FSL Club", "Dec 5", title = "Greetings", note = "Practise these 4 signs before our class on Friday.", signs = 4,
        )),
        sample(mockup = "scr-54b", ClassWorkStartState("Grade 9 FSL Club", "Dec 6", lesson = PublicLesson(CourseId.EVERYDAY, 3))),
    ),
)
