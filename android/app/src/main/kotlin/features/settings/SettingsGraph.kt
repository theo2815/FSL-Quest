package ph.fslquest.app.features.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.ProgressRoute
import ph.fslquest.app.SettingsRoute
import ph.fslquest.app.StoreFailedScreen

/** SCR-38 at its own address (S2-20): a guest's settings. */
fun NavGraphBuilder.settingsGraph(c: AppContainer, nav: Nav) {
    composable<SettingsRoute> {
        val vm = viewModel { SettingsViewModel(c) }
        val state by vm.state.collectAsStateWithLifecycle()
        val unsaved by vm.unsaved.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        unsaved?.let { lang ->
            StoreFailedScreen(c.text, nav, { scope.launch { vm.setLang(lang) } })
            return@composable
        }
        SettingsScreen(
            state, c.text,
            onLang = { lang -> scope.launch { vm.setLang(lang) } },
            // A guest has no teacher mode or account until S4 and S5, so these never fire.
            onTeacher = {}, onAccount = {}, onLogin = {}, onCreateClass = {}, onNotNow = {},
            onPrivacy = nav::privacy,
            onHome = { nav.tab(HomeRoute) },
            onPractice = { nav.tab(PracticeRoute) }, onProgress = { nav.tab(ProgressRoute) },
        )
    }
}
