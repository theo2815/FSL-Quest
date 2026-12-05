package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKeys

/** The gallery's sample state of SCR-11 (never in a release build). The lesson name is a sample until the lesson list is final. */
val lessonIntroScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-11", leads = mapOf("onClose" to "scr-10a", "onStart" to "scr-12a")) { text, on ->
            LessonIntroScreen(LessonIntroState(Header(TextKeys.s10_l1)), text, onClose = on("onClose"), onStart = on("onStart"))
        },
        // A lesson with no camera step: no camera tips (FR-48).
        Sample(mockup = "scr-11-nocamera", leads = mapOf("onClose" to "scr-10a", "onStart" to "scr-12a")) { text, on ->
            LessonIntroScreen(LessonIntroState(Header(TextKeys.s10_l1, noCamera = true)), text, onClose = on("onClose"), onStart = on("onStart"))
        },
    ),
)
