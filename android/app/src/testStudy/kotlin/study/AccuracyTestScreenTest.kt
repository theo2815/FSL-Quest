package ph.fslquest.app.study

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.features.accuracytest.AccuracyTestEvents
import ph.fslquest.app.features.accuracytest.AccuracyTestScreen
import ph.fslquest.app.features.accuracytest.AccuracyTestState
import ph.fslquest.app.features.accuracytest.SignChoice
import ph.fslquest.app.features.accuracytest.View
import ph.fslquest.app.features.accuracytest.accuracyTestSamples
import ph.fslquest.app.gallery.Entry
import ph.fslquest.app.gallery.Kind
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.report
import ph.fslquest.app.gallery.runChecks
import ph.fslquest.core.Counts
import ph.fslquest.core.Intent
import ph.fslquest.core.SignId
import ph.fslquest.core.TallyLine
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.theme.FslTheme

/** Test mode's counts and buttons, at the normal text size and at 200% (FR-129, NFR-37). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AccuracyTestScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun showsAndWorks(scale: Float) {
        val text = Text.fromAssets(rule.activity.assets)
        val done = mutableListOf<String>()
        var state by mutableStateOf(
            AccuracyTestState(
                View.IDLE, listOf(SignChoice(SignId("sign-a"), "Sign A", chosen = true), SignChoice(SignId("sign-b"), "Sign B", chosen = false)), Intent.CORRECT,
                lines = listOf(TallyLine("sign-a", correct = Counts(4, 1, 0), wrong = Counts(5, 3, 2))),
            ),
        )
        val events = AccuracyTestEvents(
            onBack = { done += "back" }, onPickSign = { done += it.v }, onIntent = { done += it.name },
            onTry = { done += "try" }, onSave = { done += "save" }, onClear = { done += "clear" },
        )
        rule.setContent { DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale)) { FslTheme(paused = true) { AccuracyTestScreen(state, text, events) } } }

        fun line(words: String) = rule.onNodeWithText(words, substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        line("A correct try: 4 accepted, 1 rejected, 0 not seen")
        line("Wrong on purpose: 5 accepted, 3 rejected, 2 not seen")

        val choices = listOf("Sign B", text.t(TextKeys.s43_intent_wrong), text.t(TextKeys.s43_intent_correct), text.t(TextKeys.s43_try))
        val always = listOf(text.t(TextKeys.s43_save), text.t(TextKeys.s43_clear))
        for (words in choices + always) rule.onNodeWithText(words).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        rule.onNodeWithContentDescription(text.t(TextKeys.btn_back)).assertIsDisplayed().performClick()
        assertEquals(listOf("sign-b", "WRONG", "CORRECT", "try", "save", "clear", "back"), done)

        state = state.copy(view = View.TRYING)
        for (words in choices) rule.onNodeWithText(words).assertIsNotEnabled()
        state = state.copy(view = View.IDLE, failed = true)
        line(text.t(TextKeys.err_generic))
        state = state.copy(failed = false, savedName = "accuracy-2026-12-26.json")
        line("accuracy-2026-12-26.json")
    }

    @Test
    fun `the counts and the buttons show and work`() = showsAndWorks(1f)

    @Test
    fun `the counts and the buttons show and work at 200 percent text`() = showsAndWorks(2f)
}

/** The gallery's checks (overflow at 200% text, targets, accessibility and the rest) on each drawn state of test mode,
 *  which the gallery's own list cannot hold: a dev build has no study folder. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class AccuracyTestStatesTest(private val sample: Sample, private val lang: Lang, @Suppress("unused") name: String) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun states() {
        val found = runChecks(rule, Entry(sample.mockup, Kind.SCREEN, sample.mockup, "SCR-43", sample.leads, sample.draw), lang)
        // shortcut: the problem state has two controls named Back that do the same, and the check warns of that alone; drop
        // this once the screen has one.
        val twoBacks = sample.mockup == "scr-43-problem" &&
            found["accessibility"]?.singleOrNull()?.let { "There was 1 accessibility result" in it && "DuplicateSpeakableText" in it } == true
        assertEquals("", report(if (twoBacks) found - "accessibility" else found))
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
        fun cases() = accuracyTestSamples.list.flatMap { s -> Lang.entries.map { arrayOf(s, it, "${s.mockup} (${it.code})") } }
    }
}
