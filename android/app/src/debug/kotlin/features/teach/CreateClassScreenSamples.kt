package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

private val createLeads = mapOf("onBack" to "scr-71a", "onCreate" to "scr-73a")

private fun sample(mockup: String, state: CreateClassState, leads: Map<String, String?> = createLeads) =
    Sample(mockup, leads) { text, on -> CreateClassScreen(state, text, onBack = on("onBack"), onCreate = { on("onCreate")() }) }

/** The gallery's sample states of SCR-72 (never in a release build). The class name is a sample. */
val createClassScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-72a", CreateClassState(CreateStatus.TYPE, "Grade 9 FSL Club")),
        sample(mockup = "scr-72b", CreateClassState(CreateStatus.EMPTY)),
        sample(mockup = "scr-72c", CreateClassState(CreateStatus.OFFLINE, "Grade 9 FSL Club"), createLeads + ("onCreate" to null)),
    ),
)
