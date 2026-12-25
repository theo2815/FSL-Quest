package ph.fslquest.app.features.accuracytest

import ph.fslquest.app.gallery.On
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.Counts
import ph.fslquest.core.Intent
import ph.fslquest.core.Outcome
import ph.fslquest.core.SignId
import ph.fslquest.core.TallyLine
import ph.fslquest.data.Text

private val leads = mapOf(
    "onBack" to "scr-43a", "onPickSign" to "scr-43a", "onIntent" to "scr-43a", "onTry" to "scr-43b", "onSave" to "scr-43c", "onClear" to "scr-43a",
)

private fun sample(mockup: String, state: AccuracyTestState) = Sample(mockup, leads) { text: Text, on: On ->
    AccuracyTestScreen(
        state, text,
        AccuracyTestEvents(
            onBack = on("onBack"), onPickSign = { on("onPickSign")() }, onIntent = { on("onIntent")() },
            onTry = on("onTry"), onSave = on("onSave"), onClear = on("onClear"),
        ),
    )
}

private val signs = listOf(SignChoice(SignId("sign-a"), "Sign A", chosen = true), SignChoice(SignId("sign-b"), "Sign B", chosen = false))
private val lines = listOf(
    TallyLine("sign-a", correct = Counts(4, 1, 0), wrong = Counts(0, 3, 1)),
    TallyLine("sign-b", correct = Counts(2, 0, 1), wrong = Counts(1, 2, 0)),
)
private val idle = AccuracyTestState(View.IDLE, signs, Intent.CORRECT)

/** The sample states of SCR-43, for tools/states.py (the website's AccuracyTestScreen.samples.ts). Not in the gallery's
 *  list: a dev build has no study folder. The signs are stand-in labels and the counts are samples. */
val accuracyTestSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-43a", idle),
        sample(mockup = "scr-43b", idle.copy(view = View.TRYING, lines = lines)),
        sample(mockup = "scr-43c", idle.copy(view = View.RESULT, outcome = Outcome.MATCHED, lines = lines, savedName = "accuracy-2026-12-07.json")),
        sample(mockup = "scr-43-cantsee", idle.copy(view = View.RESULT, intent = Intent.WRONG, outcome = Outcome.CANT_SEE, lines = lines)),
        sample(mockup = "scr-43-problem", idle.copy(view = View.PROBLEM, lines = lines)),
    ),
)
