package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.lastMinute
import ph.fslquest.app.features.teach.CreateClassScreen
import ph.fslquest.app.features.teach.CreateClassState
import ph.fslquest.app.features.teach.CreateStatus
import ph.fslquest.app.features.teach.ExamPickScreen
import ph.fslquest.app.features.teach.ExamPickState
import ph.fslquest.app.features.teach.LessonDetailsScreen
import ph.fslquest.app.features.teach.LessonDetailsState
import ph.fslquest.app.features.teach.LessonStatus
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.Numbers
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Text
import ph.fslquest.ui.theme.FslTheme

/** The name and note limits and the last minute come from numbers.json, the same as the website's
 *  numbers-in-screens.test.ts (F-030, F-029; FR-133): other numbers in the file give other limits. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class LimitsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val file = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
    // Other numbers than the file's, so a number typed into a screen would fail.
    private val other = file.copy(limits = file.limits.copy(nameChars = 10, noteChars = 20, lastMinuteSeconds = 30))

    /** How many letters the [field]-th text box keeps of a long paste, with the file's numbers and then with [other]. */
    private fun kept(field: Int, screen: @Composable () -> Unit): Pair<Int, Int> {
        var n by mutableStateOf(file)
        rule.setContent { key(n) { CompositionLocalProvider(LocalNumbers provides n) { FslTheme { screen() } } } }
        fun paste(): Int {
            val box = rule.onAllNodes(hasSetTextAction())[field]
            box.performTextInput("x".repeat(1000))
            return box.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.length
        }
        val before = paste()
        n = other
        rule.waitForIdle()
        return before to paste()
    }

    private fun details(field: Int) = kept(field) {
        LessonDetailsScreen(LessonDetailsState(LessonStatus.NEW), text, {}, { _, _ -> }, {}, {}, {}, {})
    }

    @Test
    fun `the class name field stops at the name limit of the numbers file`() {
        assertEquals(60 to 10, kept(0) { CreateClassScreen(CreateClassState(CreateStatus.EMPTY), text, {}, {}) })
    }

    @Test
    fun `the exam name field stops at the name limit`() {
        assertEquals(60 to 10, kept(0) { ExamPickScreen(ExamPickState(), text, {}, { _, _ -> }, { _, _ -> }, {}) })
    }

    @Test
    fun `the lesson name field stops at the name limit`() {
        assertEquals(60 to 10, details(0))
    }

    @Test
    fun `the lesson note field stops at the note limit`() {
        assertEquals(500 to 20, details(1))
    }

    @Test
    fun `the last minute starts at the seconds of the numbers file`() {
        assertTrue(lastMinute(60, file))
        assertFalse(lastMinute(61, file))
        assertTrue(lastMinute(30, other))
        assertFalse(lastMinute(31, other))
    }
}
