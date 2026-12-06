package ph.fslquest.app.real

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.App
import ph.fslquest.app.AppContainer
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.BuildKind
import ph.fslquest.data.Lang
import ph.fslquest.data.TextKeys

/** A dev or study build says what it is above every screen; a normal build does not (FR-21, the website's twin in shell.spec.ts). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class PreviewLineTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application = RuntimeEnvironment.getApplication()

    private fun container(kind: BuildKind) =
        AppContainer(app, kind, FakeClock(), ReplayRng(0), memoryDb(), flowOf(true), realContent())

    @Test
    fun aDevBuildShowsThePreviewLineInEnglishFilipinoAndCebuano() {
        val c = container(BuildKind.DEV)
        compose.setContent { App(c) }
        for (l in Lang.entries) {
            compose.runOnIdle { c.text = c.text.inLang(l) }
            compose.onNodeWithText(c.text.inLang(l).t(TextKeys.build_preview)).assertExists()
        }
    }

    @Test
    fun aNormalBuildShowsNoPreviewLine() {
        val c = container(BuildKind.NORMAL)
        compose.setContent { App(c) }
        // Home is drawn (S2-22), and no preview line above it.
        compose.waitUntil(5_000) { compose.onAllNodesWithText(c.text.t(TextKeys.s09_title)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(c.text.t(TextKeys.build_preview)).assertDoesNotExist()
    }
}
