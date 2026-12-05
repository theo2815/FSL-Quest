package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.QuizPassed
import ph.fslquest.app.features.session.QuizResultScreen
import ph.fslquest.app.features.session.QuizResultState
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.theme.FslTheme

/** The quiz result's points line (F-060, FR-56): a first pass shows the points it added; a replay adds none, so it shows none. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class QuizResultTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    private fun show(passed: QuizPassed) = rule.setContent {
        FslTheme { QuizResultScreen(QuizResultState(Header(TextKeys.s10_l1), right = 4, total = 5, need = 3, passed = passed), text, {}, {}, {}, {}) }
    }

    // The line's words around its number ("points" in "+40 points"), so any number is found.
    private fun pointsLines() = rule.onAllNodesWithText(text.t(TextKeys.s15b_points, Slots.points to 0).trimStart('+', '0', ' '), substring = true)
        .fetchSemanticsNodes().size

    @Test
    fun `a first pass shows the points line`() {
        show(QuizPassed(stars = 2, points = 40))
        assertEquals(1, rule.onAllNodesWithText(text.t(TextKeys.s15b_points, Slots.points to 40)).fetchSemanticsNodes().size)
    }

    @Test
    fun `a replay shows no points line`() {
        show(QuizPassed(stars = 3, points = null))
        assertEquals(0, pointsLines())
    }
}
