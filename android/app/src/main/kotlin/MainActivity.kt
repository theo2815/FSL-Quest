package ph.fslquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
        val row = runBlocking { c.settings.get() }
        c.text = c.text.inLang(langOf(row?.lang))
        c.paused = row?.paused == true
        val start: Any = runBlocking { startDestination(c) }
        setContent { App(c, start) }
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) c.stopCamera.tryEmit(Unit) })
    }
}
