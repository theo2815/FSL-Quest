package ph.fslquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicText

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // UB-08 replaces this with the theme and the navigation host (App.kt).
        setContent { BasicText(applicationInfo.loadLabel(packageManager).toString()) }
    }
}
