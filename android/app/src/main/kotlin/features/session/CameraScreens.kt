package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ph.fslquest.data.Text
import ph.fslquest.signcheck.LivePreviewChecker
import ph.fslquest.signcheck.rememberCheckerPreview

/** The camera screens of a run (S3-24a), the twin of the website's CameraScreens.svelte: every holder draws them here, and
 *  "Skip for now" is on every one but the item's own result (FR-45). */
@Composable
fun CameraScreens(view: CameraView, run: CameraRun, text: Text, onClose: () -> Unit) {
    val live = if (run.cameraOn) run.activeChecker as? LivePreviewChecker else null
    // Out here, not in a screen: Start, a try and the next sign keep the same view, and it is handed back once the camera is off.
    val preview = live?.let { rememberCheckerPreview(it) }
    // TalkBack hears the dark room's message on the screen it came on, not again on the next one of the same try.
    val cameOn = remember(view.tooDark) { view::class }
    val say = view::class == cameOn
    when (view) {
        is CameraView.Permission -> CameraPermissionScreen(view.state, text, onClose, onTurnOn = run::allow, onSkip = run::skip)
        is CameraView.CheckerLoading -> CheckerLoadingScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip)
        is CameraView.Problem -> CameraProblemScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip)
        is CameraView.Ready -> SignCheckReadyScreen(view.state, text, onClose, onStart = run::startTry, onSkip = run::skip, preview = preview, mirrorPreview = false, sayDark = say)
        is CameraView.Signing -> SigningScreen(view.state, text, onClose, onSkip = run::skip, preview = preview, mirrorPreview = false, sayDark = say)
        is CameraView.Passed -> SignPassedScreen(view.state, text, onClose, onNext = run::next, onSkip = run::skip)
        is CameraView.Missed -> SignMissedScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip, sayDark = say)
        is CameraView.ItemNotPassed -> ItemNotPassedScreen(view.state, text, onClose, onNext = run::next)
    }
}
