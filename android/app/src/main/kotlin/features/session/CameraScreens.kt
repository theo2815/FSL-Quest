package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text

/** The camera screens of a run (S3-24a), the twin of the website's CameraScreens.svelte: every holder draws them here, and
 *  "Skip for now" is on every one but the item's own result (FR-45). */
@Composable
fun CameraScreens(view: CameraView, run: CameraRun, text: Text, onClose: () -> Unit) = when (view) {
    is CameraView.Permission -> CameraPermissionScreen(view.state, text, onClose, onTurnOn = run::allow, onSkip = run::skip)
    is CameraView.CheckerLoading -> CheckerLoadingScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip)
    is CameraView.Problem -> CameraProblemScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip)
    is CameraView.Ready -> SignCheckReadyScreen(view.state, text, onClose, onStart = run::startTry, onSkip = run::skip)
    is CameraView.Signing -> SigningScreen(view.state, text, onClose, onSkip = run::skip)
    is CameraView.Passed -> SignPassedScreen(view.state, text, onClose, onNext = run::next, onSkip = run::skip)
    is CameraView.Missed -> SignMissedScreen(view.state, text, onClose, onTryAgain = run::tryAgain, onSkip = run::skip)
    is CameraView.ItemNotPassed -> ItemNotPassedScreen(view.state, text, onClose, onNext = run::next)
}
