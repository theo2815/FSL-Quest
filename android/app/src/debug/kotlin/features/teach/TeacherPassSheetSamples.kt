package ph.fslquest.app.features.teach

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

// A pass leads to the flags list with nothing left to check.
private val passLeads = mapOf("onPass" to "scr-89b", "onCancel" to "scr-89a")

private fun sample(mockup: String, state: (Text) -> TeacherPassState) = Sample(mockup, passLeads) { text, on ->
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        AppFrame { TeacherPassSheet(state(text), text, onPass = on("onPass"), onCancel = on("onCancel")) }
    }
}

// The students, the work and the signs are samples.
private fun Text.ana() = TeacherPassState("Ana Reyes", sampleSign("sign-red", TextKeys.sg_red), ItemStatus.FLAGGED, title = "Colors")

/** The gallery's sample states of SCR-90 (never in a release build), drawn open in place. */
val teacherPassSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-90a", { it.ana().copy(checked = true) }),
        sample(mockup = "scr-90b", {
            TeacherPassState("Bea Mendoza", it.sampleSign("sign-thanks", TextKeys.s12b_word), ItemStatus.SKIPPED, lesson = PublicLesson(CourseId.EVERYDAY, 3), checked = true)
        }),
        sample(mockup = "scr-90c", { it.ana().copy(offline = true) }),
        // As the app opens it (OS-20): the box unticked and Pass off until the teacher ticks it.
        sample(mockup = "scr-90d", { it.ana().copy(status = ItemStatus.NOT_PASSED) }),
    ),
)
