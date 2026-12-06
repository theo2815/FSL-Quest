package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: (Text) -> ChallengeResultState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    ChallengeResultScreen(state(text), text, onClose = on("onClose"), onContinue = on("onContinue"), onTryAgain = on("onTryAgain"), onMap = on("onMap"))
}

private val header = Header(TextKeys.s10_challenge, run = Run.CHALLENGE)
private val quiz = Count(5, 6)

/** The gallery's sample states of SCR-28 (never in a release build). The counts and points are samples. */
val challengeResultScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-28a",
            { ChallengeResultState(header, ChallengeOutcome.MASTERED, quiz, need = 4, CameraItems(4, 0, 4), points = 90, opened = it.t(TextKeys.s29_title)) },
            mapOf("onClose" to "scr-10b", "onContinue" to "scr-29a", "onTryAgain" to null, "onMap" to null),
        ),
        sample(
            mockup = "scr-28b",
            { ChallengeResultState(header, ChallengeOutcome.COMPLETED, quiz, need = 4, CameraItems(3, 1, 4), points = 80, opened = it.t(TextKeys.s29_title)) },
            mapOf("onClose" to "scr-10b", "onContinue" to "scr-29a", "onTryAgain" to "scr-26", "onMap" to null),
        ),
        sample(
            mockup = "scr-28c",
            { ChallengeResultState(header, ChallengeOutcome.NOT_COMPLETED, Count(3, 6), need = 4, CameraItems(0, 0, 4), close = true) },
            mapOf("onClose" to "scr-10b", "onContinue" to null, "onTryAgain" to "scr-26", "onMap" to "scr-10b"),
        ),
        // Completed with no camera step: no camera fact, no "what makes it Mastered" line (FR-48).
        sample(
            mockup = "scr-28-nocamera",
            { ChallengeResultState(header.copy(noCamera = true), ChallengeOutcome.COMPLETED, quiz, need = 4, CameraItems(0, 0, 0), points = 80, opened = it.t(TextKeys.s29_title)) },
            mapOf("onClose" to "scr-10b", "onContinue" to "scr-29a", "onTryAgain" to "scr-26", "onMap" to null),
        ),
    ),
)
