package ph.fslquest.app.features.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.LanguageRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.WelcomeRoute

/** Where the app opens: the language choice on a first open, Home on every later one (FR-01, FR-15). */
suspend fun startDestination(c: AppContainer): Any = if (c.settings.get()?.firstOpenDone == true) HomeRoute else LanguageRoute

/** SCR-01, then SCR-02, then Home. Each tap saves, then moves on, on the main thread whatever thread the save ends on. */
fun NavGraphBuilder.onboardingGraph(c: AppContainer, nav: Nav) {
    composable<LanguageRoute> {
        val vm = viewModel { OnboardingViewModel(c) }
        val scope = rememberCoroutineScope { Dispatchers.Main.immediate }
        LanguageScreen(c.text, onPick = { lang -> scope.launch { vm.pick(lang); nav.welcome() } })
    }
    composable<WelcomeRoute> {
        val vm = viewModel { OnboardingViewModel(c) }
        val state by vm.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope { Dispatchers.Main.immediate }
        WelcomeScreen(state, c.text, onStart = { scope.launch { vm.startAsGuest(); nav.home() } }, onLogin = {}) // no Log in until S4
    }
}
