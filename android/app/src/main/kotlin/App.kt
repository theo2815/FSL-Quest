package ph.fslquest.app

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ph.fslquest.app.features.account.accountGraph
import ph.fslquest.app.features.onboarding.onboardingGraph
import ph.fslquest.app.features.session.sessionGraph
import ph.fslquest.app.features.settings.settingsGraph
import ph.fslquest.core.BuildKind
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Icon
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The navigation host, handed the one container. Each feature adds its graph here (`<feature>Graph(c, nav)`, S2-15b on),
 *  opened with IDs only (code-structure § 3, Routes.kt). The words are the container's text, in the stored language. */
@Composable
fun App(c: AppContainer, start: Any = HomeRoute) {
    val controller = rememberNavController()
    val activity = LocalActivity.current
    val nav = remember(controller) { Nav(controller) { activity?.finish() } }
    FslTheme(paused = c.paused) {
        // A normal build draws the screens as before; a dev or study one puts the preview line under the status bar.
        val preview = c.kind != BuildKind.NORMAL
        Column {
            if (preview) Box(Modifier.statusBarsPadding()) { PreviewLine(c.text) }
            NavHost(controller, start, if (preview) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier) {
                onboardingGraph(c, nav)
                // shortcut: a stand-in until S2-22 calls homeGraph
                composable<HomeRoute> { StartScreen(c.text) }
                settingsGraph(c, nav)
                accountGraph(c, nav)
                sessionGraph(c, nav)
            }
        }
    }
}

/** The app's name, one line and one icon, in both fonts: the same start page as the website's. */
@Composable
private fun StartScreen(text: Text) {
    val type = LocalType.current
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Tokens.space4, vertical = Tokens.space6),
        verticalArrangement = Arrangement.spacedBy(Tokens.space3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(R.drawable.ic_tree_palm, color = Tokens.cPrimary)
        BasicText(
            text.t(TextKeys.brand),
            Modifier.semantics { heading() },
            style = type.display.copy(fontSize = Tokens.text3xl, textAlign = TextAlign.Center),
        )
        BasicText(text.t(TextKeys.s02_lead), style = type.body.copy(fontSize = Tokens.textLg, textAlign = TextAlign.Center))    }
}
