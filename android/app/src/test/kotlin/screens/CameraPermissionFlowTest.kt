package ph.fslquest.app.screens

import android.Manifest
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.CameraPermissionOutcome
import ph.fslquest.app.MainActivity
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.openAppCameraSettings
import ph.fslquest.app.rememberCameraPermissionRequester

/** Asking for the camera, and hiding the camera step from recents (S3-27b1; F-225, F-285). No camera: the phone's answer is given. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class CameraPermissionFlowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** The phone's dialog: it answers [allow] at once and keeps what was asked. */
    private class Dialog(private val allow: Boolean) : ActivityResultRegistryOwner {
        val asked = mutableListOf<Any?>()
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                asked += input
                dispatchResult(requestCode, allow)
            }
        }
    }

    private fun ask(dialog: Dialog): List<CameraPermissionOutcome> {
        val outcomes = mutableListOf<CameraPermissionOutcome>()
        lateinit var request: () -> Unit
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialog) { request = rememberCameraPermissionRequester { outcomes += it } }
        }
        rule.runOnIdle { assertEquals(emptyList<Any?>(), dialog.asked + outcomes) } // drawing the step never asks by itself
        rule.runOnIdle { request() }
        rule.waitForIdle()
        return outcomes
    }

    private fun canAskAgain(yes: Boolean) =
        shadowOf(rule.activity.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, yes)

    @Test
    fun `FR-46 camera permission - granted reports GRANTED without asking`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val dialog = Dialog(allow = false)
        assertEquals(listOf(CameraPermissionOutcome.GRANTED), ask(dialog))
        assertEquals(emptyList<Any?>(), dialog.asked)
    }

    @Test
    fun `FR-46 camera permission - allowed in the dialog reports GRANTED`() {
        val dialog = Dialog(allow = true)
        assertEquals(listOf(CameraPermissionOutcome.GRANTED), ask(dialog))
        assertEquals(listOf<Any?>(Manifest.permission.CAMERA), dialog.asked)
    }

    @Test
    fun `FR-46 camera permission - refused once reports REFUSED_ONCE`() {
        canAskAgain(true)
        assertEquals(listOf(CameraPermissionOutcome.REFUSED_ONCE), ask(Dialog(allow = false)))
    }

    @Test
    fun `FR-46 camera permission - refused for good reports BLOCKED`() {
        canAskAgain(false)
        assertEquals(listOf(CameraPermissionOutcome.BLOCKED), ask(Dialog(allow = false)))
    }

    @Test
    fun `FR-46 openAppCameraSettings opens this app's page in the phone's settings`() {
        for (context in listOf(rule.activity, RuntimeEnvironment.getApplication())) {
            openAppCameraSettings(context)
            val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
            assertEquals("package:ph.fslquest.app", intent.dataString)
        }
    }

    @Test
    fun `FR-45 openAppCameraSettings on a phone with no such page leaves the screen as it is`() {
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true) // an intent nobody answers now throws
        openAppCameraSettings(rule.activity)
        assertEquals(null, shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)
    }

    @Test
    fun `F-285 setCameraSecure sets FLAG_SECURE on MainActivity and clears it`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        fun secure() = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        assertEquals(false, secure())
        activity.setCameraSecure(true)
        assertEquals(true, secure())
        activity.setCameraSecure(false)
        assertEquals(false, secure())
    }
}
