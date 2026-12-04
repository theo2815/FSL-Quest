package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private val assignLeads = mapOf("onBack" to "scr-73b", "onCourse" to null, "onAssign" to "scr-73b")
private val four = (1..4).map { AssignItem(it) }

private fun sample(mockup: String, state: AssignLessonState, leads: Map<String, String?> = assignLeads) = Sample(mockup, leads) { text, on ->
    AssignLessonScreen(state, text, onBack = on("onBack"), onCourse = { on("onCourse")() }, onAssign = { _, _ -> on("onAssign")() })
}

/** The gallery's sample states of SCR-81 (never in a release build). The dates are samples; "Dec 6" keeps its day on its line. */
val assignLessonScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-81a", AssignLessonState(AssignStatus.PICK, CourseId.EVERYDAY, four, lesson = 3, due = "2026-12-06")),
        sample(mockup = "scr-81b", AssignLessonState(AssignStatus.ASSIGNED, CourseId.EVERYDAY, four.map { if (it.n == 3) it.copy(assigned = "Dec 6") else it })),
        sample(mockup = "scr-81c", AssignLessonState(AssignStatus.OFFLINE, CourseId.EVERYDAY, four, lesson = 3, due = "2026-12-06"), assignLeads + ("onAssign" to null)),
    ),
)
