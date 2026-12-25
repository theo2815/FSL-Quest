package ph.fslquest.app.features.progress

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

/** Progress (SCR-35) at its address (S2-26). It reads the stored facts again when it opens. */
fun NavGraphBuilder.progressGraph(c: AppContainer, nav: Nav) {
    composable<ProgressRoute> {
        val vm = viewModel { ProgressViewModel(c) }
        val state by vm.state.collectAsStateWithLifecycle()
        val failed by vm.failed.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        LaunchedEffect(Unit) { vm.load() }
        if (failed) StoreFailedScreen(c.text, nav, { scope.launch { vm.load() } })
        state?.let {
            ProgressScreen(
                it, c.text,
                onOpenCourse = { id -> vm.onOpenCourse(nav, id) },
                onCertificate = { id -> vm.onCertificate(nav, id) },
                onNext = { vm.onNext(nav) },
                onHome = { nav.tab(HomeRoute) },
                onPractice = { nav.tab(PracticeRoute) },
                onSettings = { nav.tab(SettingsRoute) },
            )
        }
    }
}
