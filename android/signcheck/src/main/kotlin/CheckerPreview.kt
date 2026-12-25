package ph.fslquest.signcheck

import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/** The live picture of [checker]. It is a mirror already (FR-50): PreviewView flips the front camera, so its frame must not. */
@Composable
fun CheckerPreview(checker: LivePreviewChecker, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val previewView = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
    DisposableEffect(checker, previewView) {
        checker.attachPreview(previewView)
        onDispose { checker.detachPreview(previewView) }
    }
}
