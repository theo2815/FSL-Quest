package ph.fslquest.app.features.session

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ph.fslquest.app.AppContainer
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.Nav
import ph.fslquest.core.LessonId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.Loading

/**
 * The lesson's address (S2-15b, F-186): one [LessonViewModel] per open lesson, drawing the existing screens. Back, the
 * system's or a screen's close, leaves with the run already saved, so the next open resumes at the saved step.
 */
// shortcut: text is the App's (MainActivity's lang extra) until S2-20 stores the language.
fun NavGraphBuilder.sessionGraph(c: AppContainer, nav: Nav, text: Text = c.text) {
    composable<LessonRoute> { entry ->
        val route = entry.toRoute<LessonRoute>()
        val vm = viewModel { LessonViewModel(c, LessonId(route.id), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val left by vm.left.collectAsStateWithLifecycle()
        LaunchedEffect(left) { if (left) nav.back() }
        BackHandler(true) { vm.close() }
        when (val v = view) {
            LessonView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            LessonView.Missing -> ErrorState(
                title = text.t(TextKeys.lesson_missing_title),
                text = text.t(TextKeys.lesson_missing_text),
                actions = { Button(label = text.t(TextKeys.btn_tohome), onClick = { nav.back() }) }, // Home comes with S2-22
            )
            is LessonView.Intro -> LessonIntroScreen(v.state, text, onClose = vm::close, onStart = vm::next)
            is LessonView.Learn -> LearnScreen(
                v.state, text, onClose = vm::close, onNext = vm::next, onBack = vm::back, onHalf = vm::half,
                onPause = {}, onTryAgain = {}, // a still letter shows no video tools; pause is a setting (S2-20)
            )
            is LessonView.WatchPick -> WatchPickScreen(v.state, text, onClose = vm::close, onPick = vm::pick, onNext = vm::next)
            is LessonView.Match -> MatchScreen(v.state, text, onClose = vm::close, onPick = vm::pick, onNext = vm::next)
            is LessonView.QuizResult -> QuizResultScreen(v.state, text, onClose = vm::close, onRetry = vm::retry, onReview = vm::review, onGo = vm::next)
            is LessonView.Summary -> LessonSummaryScreen(v.state, text, onClose = vm::close, onContinue = vm::continueAfterSummary, onSeeBadge = {}) // badges: S2-23
        }
    }
}
