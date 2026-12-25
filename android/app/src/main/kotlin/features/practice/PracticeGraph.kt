package ph.fslquest.app.features.practice

import androidx.compose.runtime.LaunchedEffect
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

/** Practice (SCR-36) at its address (S2-26). It reads the stored facts again when it opens. */
fun NavGraphBuilder.practiceGraph(c: AppContainer, nav: Nav) {
    composable<PracticeRoute> {
        val vm = viewModel { PracticeViewModel(c) }
        val state by vm.state.collectAsStateWithLifecycle()
        val failed by vm.failed.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        LaunchedEffect(Unit) { vm.load() }
        if (failed) StoreFailedScreen(c.text, nav, { scope.launch { vm.load() } })
        state?.let {
            PracticeScreen(
                it, c.text,
                onReview = { vm.onReview(nav) },
                onShuffle = { vm.onShuffle(nav) },
                onReplay = { id -> vm.onReplay(nav, id) },
                onSignCheckLater = { id -> vm.onSignCheckLater(nav, id) },
                onHome = { nav.tab(HomeRoute) },
                onProgress = { nav.tab(ProgressRoute) },
                onSettings = { nav.tab(SettingsRoute) },
            )
        }
    }
}
