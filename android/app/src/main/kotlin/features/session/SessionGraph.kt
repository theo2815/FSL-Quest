package ph.fslquest.app.features.session

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CameraPermissionOutcome
import ph.fslquest.app.ChallengeRoute
import ph.fslquest.app.FinalQuestRoute
import ph.fslquest.app.LessonRoute
import ph.fslquest.app.MainActivity
import ph.fslquest.app.Nav
import ph.fslquest.app.PracticeRunRoute
import ph.fslquest.app.SignCheckRoute
import ph.fslquest.app.hasCameraPermission
import ph.fslquest.app.openAppCameraSettings
import ph.fslquest.app.rememberCameraPermissionRequester
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Loading
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/**
 * The lesson's address (S2-15b, F-186): one [LessonViewModel] per open lesson, drawing the existing screens. Back, the
 * system's or a screen's close, leaves with the run already saved, so the next open resumes at the saved step.
 */
fun NavGraphBuilder.sessionGraph(c: AppContainer, nav: Nav) {
    composable<LessonRoute> { entry ->
        val text = c.text
        val route = entry.toRoute<LessonRoute>()
        val vm = viewModel { LessonViewModel(c, LessonId(route.id), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val left by vm.left.collectAsStateWithLifecycle()
        LaunchedEffect(left) { if (left) nav.back() }
        var sheet by rememberSaveable { mutableStateOf(false) }
        BackHandler(true) { vm.close() }
        when (val v = view) {
            LessonView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            StoreFailed -> StoreFailedScreen(text, nav, vm::tryAgain)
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
            is CameraView -> CameraStepHost(v, vm.cameraRun, text, onClose = vm::close)
            is LessonView.Skipped -> SkippedScreen(v.state, text, onClose = vm::close, onContinue = vm::continueAfterSkipped)
            is LessonView.Summary -> {
                LessonSummaryScreen(v.state, text, onClose = vm::close, onContinue = vm::continueAfterSummary, onSeeBadge = { sheet = true })
                if (sheet && v.state.badges.isNotEmpty()) NewBadgeSheet(NewBadgeState(v.state.badges), text, onOk = { sheet = false })
            }
        }
    }
    composable<ChallengeRoute> { entry ->
        val text = c.text
        val route = entry.toRoute<ChallengeRoute>()
        val vm = viewModel { ChallengeViewModel(c, ChallengeId(route.id), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val close = { vm.close(nav) }
        BackHandler(true) { if (view is ChallengeView.Result) vm.leave(nav) else close() }
        when (val v = view) {
            ChallengeView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            StoreFailed -> StoreFailedScreen(text, nav, vm::tryAgain)
            ChallengeView.Missing -> Missing(text, nav)
            is ChallengeView.Start -> ChallengeStartScreen(v.state, text, onClose = close, onStart = vm::begin)
            is ChallengeView.WatchPick -> WatchPickScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is ChallengeView.Match -> MatchScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is CameraView -> CameraStepHost(v, vm.cameraRun, text, onClose = close)
            is ChallengeView.Result -> ChallengeResultScreen(
                v.state, text, onClose = { vm.leave(nav) }, onContinue = { vm.onContinue(nav) }, onTryAgain = vm::again, onMap = { vm.leave(nav) },
            )
        }
    }
    composable<FinalQuestRoute> { entry ->
        val text = c.text
        val route = entry.toRoute<FinalQuestRoute>()
        val vm = viewModel { FinalQuestViewModel(c, FinalQuestId(route.id), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val close = { vm.close(nav) }
        BackHandler(true) { if (view is FinalQuestView.Result) vm.leave(nav) else close() }
        when (val v = view) {
            FinalQuestView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            StoreFailed -> StoreFailedScreen(text, nav, vm::tryAgain)
            FinalQuestView.Missing -> Missing(text, nav)
            // A guest's sign-up door waits for accounts (S4): the start screen draws no sign-up button then.
            is FinalQuestView.Start -> FinalQuestStartScreen(v.state, text, onClose = close, onStart = vm::begin, onSignUp = {})
            is FinalQuestView.WatchPick -> WatchPickScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is FinalQuestView.Match -> MatchScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is CameraView -> CameraStepHost(v, vm.cameraRun, text, onClose = close)
            is FinalQuestView.Result -> FinalQuestResultScreen(
                v.state, text, onClose = { vm.leave(nav) }, onCertificate = { vm.onCertificate(nav) }, onTryAgain = vm::again,
                onReview = nav::practice, onMap = { vm.leave(nav) },
            )
        }
    }
    // A practice set (S2-26): never saved, so Back and every way out go to Practice and leave no entry behind.
    composable<PracticeRunRoute> { entry ->
        val text = c.text
        val route = entry.toRoute<PracticeRunRoute>()
        val kind = PracticeKind.entries.find { it.name.lowercase() == route.kind }
        if (kind == null) { // an address with any other word goes back to Practice
            LaunchedEffect(Unit) { nav.practice() }
            return@composable
        }
        val vm = viewModel { PracticeRunViewModel(c, kind, route.lessonId?.let(::LessonId), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val close = { vm.close(); nav.practice() }
        BackHandler(true) { close() }
        when (val v = view) {
            PracticeRunView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            StoreFailed -> StoreFailedScreen(text, nav, vm::tryAgain)
            PracticeRunView.Refused -> LaunchedEffect(Unit) { nav.practice() }
            PracticeRunView.Empty -> EmptyState(text.t(TextKeys.s36b_title), R.drawable.ic_book_open, text.t(TextKeys.s36b_text)) {
                Button(text.t(TextKeys.s37_back), nav::practice, kind = ButtonKind.SECOND, icon = R.drawable.ic_rotate_ccw)
            }
            is PracticeRunView.WatchPick -> WatchPickScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is PracticeRunView.Match -> MatchScreen(v.state, text, onClose = close, onPick = vm::pick, onNext = vm::next)
            is CameraView -> CameraStepHost(v, vm.cameraRun, text, onClose = close)
            // Try again, Watch again and Go are not drawn at a practice end.
            is PracticeRunView.End -> QuizResultScreen(v.state, text, onClose = close, onRetry = {}, onReview = {}, onGo = {}, onPracticeList = close)
        }
    }
    // Sign Check later (S3-26a, FR-134): never saved, so Back and every way out lead to the course's quest map.
    composable<SignCheckRoute> { entry ->
        val text = c.text
        val route = entry.toRoute<SignCheckRoute>()
        val vm = viewModel { SignCheckLaterViewModel(c, LessonId(route.lessonId), text) }
        val view by vm.view.collectAsStateWithLifecycle()
        val done by vm.done.collectAsStateWithLifecycle()
        LaunchedEffect(done) { done?.let(nav::courseAfterSignCheck) }
        val close = { vm.close(); vm.card?.let(nav::courseAfterSignCheck) ?: nav.back() }
        BackHandler(true) { close() }
        when (val v = view) {
            SignCheckLaterView.Loading -> Loading(text.t(TextKeys.lesson_loading))
            StoreFailed -> StoreFailedScreen(text, nav, vm::tryAgain)
            SignCheckLaterView.Missing -> Missing(text, nav)
            SignCheckLaterView.Refused -> LaunchedEffect(Unit) { nav.home() }
            is CameraView -> CameraStepHost(v, vm.cameraRun, text, onClose = close)
        }
    }
}

/** An ID the content does not have: the missing screen, and Home. */
@Composable
private fun Missing(text: Text, nav: Nav) = ErrorState(
    title = text.t(TextKeys.lesson_missing_title),
    text = text.t(TextKeys.lesson_missing_text),
    actions = { Button(label = text.t(TextKeys.btn_tohome), onClick = { nav.home() }) },
)

/** [StoreFailed]: the website's line for a failed store (AccuracyTestScreen), a new try, and Home. */
@Composable
private fun StoreFailedScreen(text: Text, nav: Nav, onTryAgain: () -> Unit) = AppFrame {
    CardScreen {
        InlineStatus(
            R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.err_generic),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, tone = Tone.MISS, status = "store-failed",
        )
        ActionRow {
            Button(text.t(TextKeys.btn_tryagain), onTryAgain, icon = R.drawable.ic_refresh_cw)
            Button(text.t(TextKeys.btn_tohome), nav::home, kind = ButtonKind.SECOND)
        }
    }
}

private fun CameraView.header(): Header? = when (this) {
    is CameraView.Permission -> state.header
    is CameraView.Problem -> state.header
    else -> null
}

/**
 * Every camera step of a run: [CameraScreens], with the phone's own question before the camera (FR-46, F-225) and the
 * window kept out of recents and screenshots (F-285). [CameraRun.allow] runs only once the phone said yes.
 */
@Composable
internal fun CameraStepHost(view: CameraView, run: CameraRun, text: Text, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? MainActivity
    DisposableEffect(activity) {
        activity?.setCameraSecure(true)
        onDispose { activity?.setCameraSecure(false) }
    }
    val header = view.header()
    // The phone's no, shown over the run's own screen; forgotten as soon as the run moves on to any other screen.
    var refused by remember(header == null) { mutableStateOf<CameraProblem?>(null) }
    val problem = refused ?: (view as? CameraView.Problem)?.state?.problem
    val request = rememberCameraPermissionRequester { outcome ->
        refused = when (outcome) {
            CameraPermissionOutcome.GRANTED -> null
            CameraPermissionOutcome.REFUSED_ONCE -> CameraProblem.REFUSED
            CameraPermissionOutcome.BLOCKED -> CameraProblem.BLOCKED
        }
        if (outcome == CameraPermissionOutcome.GRANTED) run.allow()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { // back from the phone's settings
        if (refused == CameraProblem.BLOCKED && hasCameraPermission(context)) {
            refused = null
            run.allow()
        }
    }
    val skip = { refused = null; run.skip() }
    when {
        header != null && (problem == CameraProblem.REFUSED || problem == CameraProblem.BLOCKED) ->
            CameraProblemScreen(CameraProblemState(header, problem), text, onClose, onSkip = skip, onTryAgain = {
                if (problem == CameraProblem.BLOCKED) {
                    refused = problem // leaving the app parks the run on its permission screen; this keeps the problem, and the start on the way back
                    openAppCameraSettings(context)
                } else {
                    request()
                }
            })
        view is CameraView.Permission -> CameraPermissionScreen(view.state, text, onClose, onTurnOn = request, onSkip = skip)
        else -> CameraScreens(view, run, text, onClose)
    }
}
