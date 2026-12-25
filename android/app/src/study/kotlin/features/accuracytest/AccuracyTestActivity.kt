package ph.fslquest.app.features.accuracytest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ph.fslquest.app.AppContainer
import ph.fslquest.app.COUNTS_FILE
import ph.fslquest.app.CameraPermissionOutcome
import ph.fslquest.app.FslApplication
import ph.fslquest.app.StoreFailedScreen
import ph.fslquest.app.rememberCameraPermissionRequester
import ph.fslquest.app.tried
import ph.fslquest.data.Lang
import ph.fslquest.ui.theme.FslTheme

/** The study build's second launcher, "FSL test mode" (src/study/AndroidManifest.xml; S3-30, FR-129). It reads nothing
 *  from the intent that opens it, and no other build holds it. */
class AccuracyTestActivity : ComponentActivity() {
    private val vm: AccuracyTestViewModel by viewModels {
        viewModelFactory {
            initializer {
                AccuracyTestViewModel(
                    (application as FslApplication).container,
                    AccuracyTestStore(File(filesDir, COUNTS_FILE), getExternalFilesDir(null)),
                )
            }
        }
    }

    /** The settings are read; until then the failed card shows and [vm], which takes its words from them, is not made. */
    private var ready by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.decorView.filterTouchesWhenObscured = true // on Android 10 and 11 another app can draw over this one
        val c = (application as FslApplication).container
        // The app's own language and motion, read before the first frame, as MainActivity does.
        ready = runBlocking { open(c) }
        setContent {
            if (!ready) {
                FslTheme(paused = c.paused) { StoreFailedScreen(c.text, null, { lifecycleScope.launch { ready = open(c) } }) }
                return@setContent
            }
            val state by vm.state.collectAsStateWithLifecycle()
            // Asked at each try, so a permission taken away in the phone's settings is seen.
            val askThenTry = rememberCameraPermissionRequester { if (it == CameraPermissionOutcome.GRANTED) vm.onTry() else vm.onRefused() }
            FslTheme(paused = c.paused) {
                AccuracyTestScreen(
                    state, c.text,
                    AccuracyTestEvents(onBack = ::finish, onPickSign = vm::onPickSign, onIntent = vm::onIntent, onTry = askThenTry, onSave = vm::onSave, onClear = vm::onClear),
                )
            }
        }
    }

    /** False when the phone cannot read the settings: the failed card shows, and its Try again reads them again. */
    private suspend fun open(c: AppContainer): Boolean = tried {
        val row = c.settings.get()
        c.text = c.text.inLang(Lang.entries.find { it.code == row?.lang } ?: Lang.EN)
        c.paused = row?.paused == true
    }

    /** Home, recents, Back and a turn of the phone all pause first; onStop comes too late for FR-54 (S3-28b). The phone's
     *  permission question pauses too: no camera is on then. */
    override fun onPause() {
        super.onPause()
        if (ready) vm.stop()
    }
}
