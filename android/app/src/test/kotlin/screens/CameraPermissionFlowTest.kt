package ph.fslquest.app.screens

import android.Manifest
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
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
import ph.fslquest.app.features.session.CameraOutcome
import ph.fslquest.app.features.session.CameraPermissionState
import ph.fslquest.app.features.session.CameraProblemState
import ph.fslquest.app.features.session.CameraRun
import ph.fslquest.app.features.session.CameraScreen
import ph.fslquest.app.features.session.CameraStepHost
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.CheckerLoadingState
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.openAppCameraSettings
import ph.fslquest.app.real.testContainer
import ph.fslquest.app.rememberCameraPermissionRequester
import ph.fslquest.core.SignId
import ph.fslquest.core.engine.Activity
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.SignChecker
import ph.fslquest.signcheck.createUnavailableChecker
import ph.fslquest.ui.theme.FslTheme

/** Asking for the camera, and hiding the camera step from recents (S3-27b1, S3-27b; F-225, F-285). No camera: the phone's answer is given. */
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
        activity.setCameraSecure(false) // one too many never costs the next step its flag
        activity.setCameraSecure(true)
        assertEquals(true, secure())
    }

    private val c = testContainer()

    /** A camera step on its first screen. [starts] counts the checks that began; [leave] is the app's stop signal (FR-54). */
    private inner class CameraStep(dialog: Dialog, checker: () -> SignChecker = ::createUnavailableChecker) {
        var starts = 0
        val outcomes = mutableListOf<CameraOutcome>()
        val leave = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val run = CameraRun({ starts += 1; checker() }, c.numbers, Activity.LESSON, CoroutineScope(Dispatchers.Main), leave) { outcomes += it }

        init {
            rule.runOnUiThread { run.begin(listOf(SignId("sign-a"))) }
            rule.setContent {
                val screen by run.screen.collectAsState()
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialog) {
                    FslTheme { CameraStepHost(viewOf(screen), run, c.text, onClose = {}) }
                }
            }
        }

        private fun viewOf(s: CameraScreen?): CameraView = when (s) {
            is CameraScreen.Problem -> CameraView.Problem(CameraProblemState(HEADER, s.problem))
            is CameraScreen.Loading -> CameraView.CheckerLoading(CheckerLoadingState(HEADER, s.failed))
            else -> CameraView.Permission(CameraPermissionState(HEADER))
        }

        /** Away to the phone's settings and back, with the camera allowed there or not. */
        fun backFromSettings(allowed: Boolean) {
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            leave.tryEmit(Unit)
            if (allowed) shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            rule.waitForIdle()
        }
    }

    private fun tap(key: TextKey) {
        rule.onNodeWithText(c.text.t(key)).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun shown(keys: List<TextKey>) {
        for (key in keys) rule.onNodeWithText(c.text.t(key), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    private fun gone(key: TextKey) {
        rule.onAllNodesWithText(c.text.t(key), useUnmergedTree = true).assertCountEquals(0)
    }

    private fun assertOpenedSettings() {
        val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent?.action)
        assertEquals("package:ph.fslquest.app", intent?.dataString)
    }

    @Test
    fun `FR-46 camera permission - granted starts the camera check once`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val dialog = Dialog(allow = false)
        val step = CameraStep(dialog)
        assertEquals(0, step.starts) // never before the tap
        tap(TextKeys.s16_on)
        assertEquals(1, step.starts)
        assertEquals(emptyList<Any?>(), dialog.asked)
        gone(TextKeys.s17a_title)
    }

    @Test
    fun `FR-46 FR-45 camera permission - refused once shows REFUSED problem with Try again and Skip for now`() {
        canAskAgain(true)
        val dialog = Dialog(allow = false)
        val step = CameraStep(dialog)
        tap(TextKeys.s16_on)
        shown(listOf(TextKeys.s17a_title, TextKeys.s17a_ins, TextKeys.btn_tryagain, TextKeys.btn_skip))
        tap(TextKeys.btn_tryagain)
        assertEquals(2, dialog.asked.size) // the phone is asked again
        assertEquals(0, step.starts) // and a no never starts the check
        tap(TextKeys.btn_skip)
        assertEquals(CameraOutcome.Skipped, step.outcomes.first())
        gone(TextKeys.s17a_title) // the next camera step begins with its own question
    }

    @Test
    fun `FR-46 FR-45 camera permission - refused for good shows BLOCKED problem with settings intent and Skip for now`() {
        canAskAgain(false)
        val step = CameraStep(Dialog(allow = false))
        tap(TextKeys.s16_on)
        shown(listOf(TextKeys.s17b_msg_blocked, TextKeys.s17d_ins, TextKeys.btn_skip))
        assertEquals(0, step.starts)
        tap(TextKeys.btn_tryagain)
        assertOpenedSettings()
        step.backFromSettings(allowed = false)
        assertEquals(0, step.starts) // still a no: the check stays off and the way out stays
        shown(listOf(TextKeys.s17b_msg_blocked, TextKeys.btn_skip))
        step.backFromSettings(allowed = true)
        assertEquals(1, step.starts)
        gone(TextKeys.s17a_title)
    }

    @Test
    fun `FR-46 camera permission - blocked in the check itself opens the settings too`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val blocked = object : SignChecker by createUnavailableChecker() {
            override suspend fun start() = throw CheckerError(CheckerFailure.BLOCKED)
        }
        val step = CameraStep(Dialog(allow = false), checker = { blocked })
        tap(TextKeys.s16_on)
        shown(listOf(TextKeys.s17b_msg_blocked, TextKeys.btn_skip))
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertEquals(1, step.starts) // a pause alone starts nothing: no one tapped
        tap(TextKeys.btn_tryagain)
        assertOpenedSettings()
        step.backFromSettings(allowed = true)
        assertEquals(2, step.starts)
    }

    @Test
    fun `F-285 FLAG_SECURE is set during a camera step and cleared on leave`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        fun secure() = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        val run = CameraRun(::createUnavailableChecker, c.numbers, Activity.LESSON, CoroutineScope(Dispatchers.Main), MutableSharedFlow()) {}
        var first by mutableStateOf(false)
        var next by mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                FslTheme {
                    for (on in listOf(first, next)) if (on) CameraStepHost(CameraView.Permission(CameraPermissionState(HEADER)), run, c.text, onClose = {})
                }
            }
        }
        rule.runOnIdle { assertEquals(false, secure()) }
        rule.runOnIdle { first = true }
        rule.runOnIdle { assertEquals(true, secure()) }
        rule.runOnIdle { next = true } // a change of route draws the next step while the last one still fades out
        rule.runOnIdle { first = false }
        rule.runOnIdle { assertEquals(true, secure()) }
        rule.runOnIdle { next = false }
        rule.runOnIdle { assertEquals(false, secure()) }
    }

    private companion object {
        val HEADER = Header(typed = "Lesson")
    }
}
