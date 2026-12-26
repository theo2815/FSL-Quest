package ph.fslquest.signcheck

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * The live picture of [checker], for every camera screen of the caller to draw, one at a time. It is one view, which moves
 * from screen to screen: with a new one CameraX opens the camera's picture again, and it goes blank (camera-steady-android).
 * The checker gets the view when a screen first draws it, and gets it back when the caller leaves this call.
 * It is a mirror already (FR-50): PreviewView flips the front camera, so its frame must not.
 */
@Composable
fun rememberCheckerPreview(checker: LivePreviewChecker): @Composable () -> Unit {
    val context = LocalContext.current
    val view = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    var drawn by remember(checker) { mutableStateOf(false) }
    if (drawn) {
        DisposableEffect(checker, view) {
            checker.attachPreview(view)
            onDispose { checker.detachPreview(view) }
        }
    }
    return {
        AndroidView({ view.apply { (parent as? ViewGroup)?.removeView(this) } }, Modifier.fillMaxSize()) // the last screen's holder still has it
        SideEffect { drawn = true }
    }
}
