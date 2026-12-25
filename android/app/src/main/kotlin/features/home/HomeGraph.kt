package ph.fslquest.app.features.home

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CourseRoute
import ph.fslquest.app.HomeRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRoute
import ph.fslquest.app.ProgressRoute
import ph.fslquest.app.SettingsRoute
import ph.fslquest.core.CARDS
import ph.fslquest.core.CardId

/** Home (SCR-09) and a course's quest map (SCR-10) at their addresses (S2-22). Each reads the stored facts again when it opens. */
fun NavGraphBuilder.homeGraph(c: AppContainer, nav: Nav) {
    composable<HomeRoute> {
        val vm = viewModel { HomeViewModel(c) }
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { vm.load() }
        state?.let {
            HomeScreen(
                it, c.text,
                onNext = { vm.onNext(nav) },
                onOpenCourse = { course -> vm.onOpenCourse(nav, course) },
                onPractice = { nav.tab(PracticeRoute) }, onProgress = { nav.tab(ProgressRoute) },
                onSettings = { nav.tab(SettingsRoute) },
            )
        }
    }
    composable<CourseRoute> { entry ->
        val card = CardId(entry.toRoute<CourseRoute>().card)
        // An address with a card name that is not one of the four opens Home.
        if (card !in CARDS) {
            LaunchedEffect(Unit) { nav.home() }
            return@composable
        }
        val vm = viewModel { QuestMapViewModel(c, card) }
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { if (!vm.load()) nav.home() }
        state?.let {
            QuestMapScreen(
                it, c.text,
                onBack = nav::back,
                onNext = { vm.onNext(nav) },
                onOpenStop = { id -> vm.onOpenStop(nav, id) },
                onSignCheckLater = { id -> vm.onSignCheckLater(nav, id) },
                onPractice = { nav.tab(PracticeRoute) }, onProgress = { nav.tab(ProgressRoute) },
                onSettings = { nav.tab(SettingsRoute) },
            )
        }
    }
}
