package ph.fslquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.fslquest.data.Lang
import ph.fslquest.data.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // shortcut: the extra "lang" (fil or ceb) picks the text language until Settings stores it (S2), like ?lang= on the website.
        val lang = Lang.entries.firstOrNull { it.code == intent.getStringExtra("lang") } ?: Lang.EN
        val text = Text.fromAssets(assets, lang)
        setContent { App(text) }
    }
}
