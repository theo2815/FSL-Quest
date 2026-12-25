package ph.fslquest.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ph.fslquest.app.features.onboarding.startDestination
import ph.fslquest.app.features.settings.langOf

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val c = (application as FslApplication).container
        // The stored language and motion before the first frame, so a Filipino or Cebuano user never sees English first.
        // shortcut: one blocking read of a tiny file on the main thread; use the splash-screen hold if the file grows
        var start by mutableStateOf(runBlocking { open(c) })
        setContent { App(c, start, onTryAgain = { lifecycleScope.launch { start = open(c) } }) }
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) c.stopCamera.tryEmit(Unit) })
    }

    /** Puts the stored language and motion in place and says where the app opens; null when the phone cannot read them,
     *  never the first open: that is for a learner who has not started. */
    private suspend fun open(c: AppContainer): Any? {
        var start: Any? = null
        tried {
            val row = c.settings.get()
            c.text = c.text.inLang(langOf(row?.lang))
            c.paused = row?.paused == true
            start = startDestination(c)
        }
        return start
    }

    /** Home or recents: the camera goes off now. ON_STOP, which stays for every other way out, comes only after the closing
     *  animation, too late for FR-54. The phone's permission question can call this too; no camera is on then. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        (application as FslApplication).container.stopCamera.tryEmit(Unit)
    }

    private var cameraSteps = 0

    /** While a camera step shows, the phone keeps no picture of it: a black card in recents, no screenshot (F-285). Counted:
     *  the next step may enter while the last one still fades out, so call it once with true and once with false for each. */
    fun setCameraSecure(active: Boolean) {
        cameraSteps = maxOf(0, cameraSteps + if (active) 1 else -1)
        if (cameraSteps > 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
