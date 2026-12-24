package ph.fslquest.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** What the phone answered. REFUSED_ONCE: the phone will still ask again. BLOCKED: only its settings can allow the camera now. */
enum class CameraPermissionOutcome { GRANTED, REFUSED_ONCE, BLOCKED }

fun hasCameraPermission(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** This app's page in the phone's settings, where a blocked camera is allowed again. */
fun openAppCameraSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) { // a phone with no such page: the screen stays, with its "Skip for now" (FR-45)
    }
}

/**
 * Asks for the camera (FR-46, F-225). Call the returned function from a tap only; it asks nothing when the camera is
 * already allowed. The answer is never stored or logged. Outside `features/`, so every camera screen can use it.
 */
@Composable
fun rememberCameraPermissionRequester(onOutcome: (CameraPermissionOutcome) -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onOutcome(
            when {
                granted -> CameraPermissionOutcome.GRANTED
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true -> CameraPermissionOutcome.REFUSED_ONCE
                // shortcut: a first dialog closed with no answer also reads as BLOCKED, the phone does not tell them apart; its settings still work, revisit if OS-8b finds it confusing
                else -> CameraPermissionOutcome.BLOCKED
            },
        )
    }
    return { if (hasCameraPermission(context)) onOutcome(CameraPermissionOutcome.GRANTED) else launcher.launch(Manifest.permission.CAMERA) }
}
