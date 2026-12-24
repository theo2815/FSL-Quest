package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private val lesson = Header(TextKeys.s10_l1, cameraOff = true)
private val lessonLeads = mapOf("onClose" to "scr-10a", "onTryAgain" to "scr-16", "onSkip" to "scr-23")
private val inExam = mapOf("onClose" to "scr-56h", "onTryAgain" to "scr-56b", "onSkip" to "scr-56g")

private fun sample(mockup: String, problem: CameraProblem, header: Header = lesson, leads: Map<String, String?> = lessonLeads) =
    Sample(mockup, leads) { text: Text, on: On ->
        CameraProblemScreen(
            CameraProblemState(header, problem), text,
            onClose = on("onClose"), onTryAgain = on("onTryAgain"), onSkip = on("onSkip"),
        )
    }

/** The gallery's sample states of SCR-17, and of SCR-56 (never in a release build). */
val cameraProblemScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-17a", CameraProblem.REFUSED),
        sample(mockup = "scr-17b", CameraProblem.MISSING),
        sample(mockup = "scr-17c", CameraProblem.IN_USE),
        sample(mockup = "scr-17d", CameraProblem.BLOCKED),
        // scr-17e is the website's phone-line state; Android's MISSING always draws the phone line.
        sample(mockup = "scr-17e", CameraProblem.MISSING),
        // SCR-56: the same failures in an exam; the timer keeps running and the skip is saved as Skipped (camera).
        sample(mockup = "scr-56d", CameraProblem.REFUSED, examHeader(665, cameraOff = true), inExam),
        sample(mockup = "scr-56e", CameraProblem.MISSING, examHeader(665, cameraOff = true), inExam),
    ),
)
