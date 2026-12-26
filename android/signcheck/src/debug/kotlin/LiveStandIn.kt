package ph.fslquest.signcheck

import android.view.View
import androidx.camera.view.PreviewView

/** [base] with a live picture slot, for tests ([STANDIN_MARK]): no camera, it only writes down which view was given and taken back. */
class LiveStandIn(base: SignChecker) : SignChecker by base, LivePreviewChecker {
    val told = mutableListOf<Pair<String, View>>()

    override fun attachPreview(previewView: PreviewView) {
        told += "attach" to previewView
    }

    override fun detachPreview(previewView: PreviewView) {
        told += "detach" to previewView
    }
}
