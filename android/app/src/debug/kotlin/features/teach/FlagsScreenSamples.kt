package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

// The names, the work and the signs are samples.
private val exam = WorkName("Alphabet Check 1")
private val leads = mapOf(
    "onBack" to "scr-87a", "onPass" to "scr-90a", "onExcuse" to "scr-88e", "onRedo" to "scr-88f", "onWork" to "scr-73b",
    "onStudents" to "scr-75a", "onClassSettings" to "scr-91a", "onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-70",
)

private fun sample(mockup: String, state: (Text) -> FlagsState) = Sample(mockup, leads) { text, on ->
    FlagsScreen(
        state(text), text, onBack = on("onBack"), onPass = { _, _ -> on("onPass")() }, onExcuse = { on("onExcuse")() }, onRedo = { on("onRedo")() },
        onWork = on("onWork"), onStudents = on("onStudents"), onClassSettings = on("onClassSettings"), onPractice = on("onPractice"),
        onProgress = on("onProgress"), onSettings = on("onSettings"),
    )
}

/** The gallery's sample states of SCR-89 (never in a release build). */
val flagsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-89a", {
            FlagsState(
                flags = listOf(CameraItem("Ana Reyes", WorkName("Colors"), it.sampleSign("sign-red", TextKeys.sg_red), ItemStatus.FLAGGED, date = "Dec 8")),
                items = listOf(
                    CameraItem("Jun Perez", exam, it.sampleSign("sign-a", TextKeys.tr_a), ItemStatus.NOT_PASSED, n = 4),
                    CameraItem("Jun Perez", exam, it.sampleSign("sign-c", TextKeys.tr_c), ItemStatus.SKIPPED, n = 5),
                    CameraItem("Bea Mendoza", WorkName(lesson = PublicLesson(CourseId.EVERYDAY, 3)), it.sampleSign("sign-thanks", TextKeys.s12b_word), ItemStatus.NOT_PASSED),
                ),
            )
        }),
        sample(mockup = "scr-89b", { FlagsState(emptyList(), emptyList()) }),
    ),
)
