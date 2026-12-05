package ph.fslquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.fslquest.data.Lang

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val c = (application as FslApplication).container
        // shortcut: the extra "lang" (fil or ceb) picks the text language until Settings stores it (S2-20).
        val lang = Lang.entries.firstOrNull { it.code == intent.getStringExtra("lang") } ?: Lang.EN
        // shortcut: the extra "lesson" (a lesson ID) opens that lesson until S2-22 gives Home and the quest map their real taps.
        val start: Any = intent.getStringExtra("lesson")?.let { LessonRoute(it) } ?: Start
        setContent { App(c, c.text.inLang(lang), start) }
    }
}
