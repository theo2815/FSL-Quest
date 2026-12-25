package ph.fslquest.app

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import ph.fslquest.app.features.account.accountGraph
import ph.fslquest.app.features.certificate.certificateGraph
import ph.fslquest.app.features.home.homeGraph
import ph.fslquest.app.features.onboarding.onboardingGraph
import ph.fslquest.app.features.practice.practiceGraph
import ph.fslquest.app.features.progress.progressGraph
import ph.fslquest.app.features.session.sessionGraph
import ph.fslquest.app.features.settings.settingsGraph
import ph.fslquest.core.BuildKind
import ph.fslquest.ui.theme.FslTheme

/** The navigation host, handed the one container. Each feature adds its graph here (`<feature>Graph(c, nav)`, S2-15b on),
 *  opened with IDs only (code-structure § 3, Routes.kt). The words are the container's text, in the stored language.
 *  [start] is null while the settings cannot be read: where to open is not known, so only the failed card shows. */
@Composable
fun App(c: AppContainer, start: Any? = HomeRoute, onTryAgain: () -> Unit = {}) {
    val controller = rememberNavController()
    val activity = LocalActivity.current
    val nav = remember(controller) { Nav(controller) { activity?.finish() } }
    CompositionLocalProvider(LocalNumbers provides c.numbers) { FslTheme(paused = c.paused) {
        // A normal build draws the screens as before; a dev or study one puts the preview line under the status bar.
        val preview = c.kind != BuildKind.NORMAL
        Column {
            if (preview) Box(Modifier.statusBarsPadding()) { PreviewLine(c.text) }
            val inner = if (preview) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier
            if (start == null) Box(inner) { StoreFailedScreen(c.text, null, onTryAgain) } else NavHost(controller, start, inner) {
                onboardingGraph(c, nav)
                homeGraph(c, nav)
                settingsGraph(c, nav)
                practiceGraph(c, nav)
                progressGraph(c, nav)
                accountGraph(c, nav)
                sessionGraph(c, nav)
                certificateGraph(c, nav)
            }
        }
    } }
}

