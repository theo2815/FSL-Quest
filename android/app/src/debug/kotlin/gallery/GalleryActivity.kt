package ph.fslquest.app.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.fslquest.data.Text

/** The debug build's second launcher, "FSL QUEST Gallery" (src/debug/AndroidManifest.xml). Never in a release build. */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val text = Text.fromAssets(assets)
        setContent { Gallery(text) }
    }
}
