package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.features.home.Backup
import ph.fslquest.app.features.home.CourseId
import ph.fslquest.app.features.home.Next
import ph.fslquest.app.features.home.QuestMapScreen
import ph.fslquest.app.features.home.QuestMapState
import ph.fslquest.app.features.home.Stop
import ph.fslquest.app.features.practice.PracticeScreen
import ph.fslquest.app.features.practice.PracticeState
import ph.fslquest.app.features.practice.Replay
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.LearnScreen
import ph.fslquest.app.features.session.LearnSign
import ph.fslquest.app.features.session.LearnState
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.StopKind
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.app.features.practice.Backup as PracticeBackup

/** The screens take content's own words and hand out content IDs (S2-13a; F-005, F-040, F-084), the twin of the
 *  website's states of S2-07a. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class RealStatesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    private val card = LearnSign(
        SignId("a"), "A", "A (fil)" to "A (ceb)", "Photo: A",
        howTo = Triple("Shape line", "Place line", "Move line"), mistake = "Mistake line",
    )

    private fun show(content: @Composable () -> Unit) = rule.setContent { FslTheme { content() } }

    private fun learn(sign: LearnSign, header: Header = Header(part = 0)) = show {
        LearnScreen(LearnState(header, Count(1, 5), sign), text, {}, {}, {}, {}, {}, {})
    }

    private fun exists(words: String) = rule.onAllNodesWithText(words, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `FR-27 the learn card shows the signs own lines`() {
        learn(card)
        for (line in listOf("Shape line", "Place line", "Move line", "Mistake line")) assertEquals(line, true, exists(line))
        assertEquals(false, exists(text.t(TextKeys.reviewer_words)))
    }

    @Test
    fun `a learn card with no variant has no also line`() {
        learn(card)
        assertEquals(false, exists(text.t(TextKeys.note_also)))
    }

    @Test
    fun `a learn card with a variant shows it`() {
        learn(card.copy(also = "Variant line"))
        assertEquals(true, exists("Variant line"))
        assertEquals(true, exists(text.t(TextKeys.note_also)))
    }

    @Test
    fun `the top bar shows a lesson name from content`() {
        learn(card, Header(typed = "Content lesson name", part = 0))
        assertEquals(true, exists("Content lesson name"))
    }

    @Test
    fun `opening a stop gives its content id`() {
        val opened = mutableListOf<String>()
        show {
            QuestMapScreen(
                QuestMapState(CourseId.ALPHABET, false, Backup.ON_PHONE, Next("alphabet-l1", "Next name", started = false), listOf(Stop("alphabet-l1", "Stop name", StopKind.LESSON, StopStatus.NOT_STARTED))),
                text, {}, {}, { opened += it }, {}, {}, {}, {},
            )
        }
        rule.onNodeWithText("Stop name", substring = true).performClick()
        assertEquals(listOf("alphabet-l1"), opened)
    }

    @Test
    fun `a replay gives the lesson id`() {
        val replayed = mutableListOf<LessonId>()
        show {
            PracticeScreen(PracticeState(PracticeBackup.ON_PHONE, 0, listOf(Replay(LessonId("alphabet-l1"), "Replay name", 2)), false), text, {}, {}, { replayed += it }, {}, {}, {}, {})
        }
        // The row sits below a phone's fold.
        rule.onNodeWithText("Replay name").performScrollTo().performClick()
        assertEquals(listOf(LessonId("alphabet-l1")), replayed)
    }
}
