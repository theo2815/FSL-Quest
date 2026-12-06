package ph.fslquest.app.features.session

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys

private fun sample(mockup: String, state: FinalQuestStartState, leads: Map<String, String?>) = Sample(mockup, leads) { text: Text, on: On ->
    FinalQuestStartScreen(state, text, onClose = on("onClose"), onStart = on("onStart"), onSignUp = on("onSignUp"))
}

/** The gallery's sample states of SCR-29 (never in a release build). The card and the counts are samples. */
val finalQuestStartScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(
            mockup = "scr-29a",
            FinalQuestStartState(Header(TextKeys.fq_name, run = Run.FINAL, backup = Backup.BACKED_UP), TextKeys.course_alphabet, items = 20, pass = 16),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-30a", "onSignUp" to null),
        ),
        sample(
            mockup = "scr-29b",
            FinalQuestStartState(Header(TextKeys.fq_name, run = Run.FINAL, backup = Backup.ON_PHONE), TextKeys.course_alphabet, items = 20, pass = 16, guest = true),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-30a", "onSignUp" to "scr-03"),
        ),
        // A guest in S2, with no account to sign up for: the guest note says a pass is kept; no sign-up line or button (audit answer 3; s2-19-fix).
        sample(
            mockup = "scr-29-guest-no-signup",
            FinalQuestStartState(Header(TextKeys.fq_name, run = Run.FINAL, backup = Backup.ON_PHONE), TextKeys.course_alphabet, items = 20, pass = 16, guest = true, accounts = false),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-30a", "onSignUp" to null),
        ),
        // A Final Quest with no camera step: no skip or tries fact (FR-48).
        sample(
            mockup = "scr-29-nocamera",
            FinalQuestStartState(Header(TextKeys.fq_name, run = Run.FINAL, backup = Backup.BACKED_UP, noCamera = true), TextKeys.course_alphabet, items = 20, pass = 16),
            mapOf("onClose" to "scr-10b", "onStart" to "scr-30a", "onSignUp" to null),
        ),
    ),
)
