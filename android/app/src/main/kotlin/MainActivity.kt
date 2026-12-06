package ph.fslquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        // shortcut: the extra "lesson" (a lesson ID) opens that lesson until S2-22 gives Home and the quest map their real taps.
        val start: Any = intent.getStringExtra("lesson")?.let { LessonRoute(it) } ?: runBlocking { startDestination(c) }
        setContent { App(c, start) }
    }
}
