package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.CameraPermissionState
import ph.fslquest.app.features.session.CameraRun
import ph.fslquest.app.features.session.CameraScreen
import ph.fslquest.app.features.session.CameraScreens
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.CheckerLoadingState
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Miss
import ph.fslquest.app.features.session.SignCheckReadyState
import ph.fslquest.app.features.session.SignMissedState
import ph.fslquest.app.features.session.SignPassedState
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.features.session.SigningState
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.SignId
import ph.fslquest.core.engine.Activity
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.LiveStandIn
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.ScriptedChecker
import ph.fslquest.signcheck.SignChecker
import ph.fslquest.ui.theme.FslTheme

/** The live picture stays one view on every camera screen (camera-steady-android; FR-50, FR-54): a new one goes blank. No camera here. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class LivePictureTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val words = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
    private val header = Header(TextKeys.s10_l1, part = 2)
    private val sign = SignRef(SignId("sign-a"), "Letter A")
    private val one = Count(1, 3)

    private var answer = CompletableDeferred<CheckAnswer>()

    /** A try is answered only when the test says so. */
    private inner class Held(val base: ScriptedChecker = ScriptedChecker(emptyList())) : SignChecker by base {
        override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer = answer.await().also { answer = CompletableDeferred() }
    }

    private val held = mutableListOf<Held>()
    private val checkers = mutableListOf<LiveStandIn>()
    private val background = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val run = CameraRun({ LiveStandIn(Held().also { held += it }).also { checkers += it } }, numbers, Activity.LESSON, MainScope(), background) {}

    private fun view(s: CameraScreen?): CameraView? = when (s) {
        CameraScreen.Permission -> CameraView.Permission(CameraPermissionState(header))
        is CameraScreen.Loading -> CameraView.CheckerLoading(CheckerLoadingState(header, s.failed))
        is CameraScreen.Ready -> CameraView.Ready(SignCheckReadyState(header, one, sign, tries = one))
        is CameraScreen.Signing -> CameraView.Signing(SigningState(header, one, sign, tries = one, reason = s.reason))
        is CameraScreen.Missed -> CameraView.Missed(SignMissedState(header, one, sign, Miss(one, MissHint.MORE_LIGHT)))
        is CameraScreen.Passed -> CameraView.Passed(SignPassedState(header, one, sign, cameraOn = true))
        else -> null
    }

    private fun show() = rule.setContent {
        val screen by run.screen.collectAsState()
        FslTheme { CompositionLocalProvider(LocalNumbers provides numbers) { view(screen)?.let { CameraScreens(it, run, words, onClose = {}) } } }
    }

    private fun act(work: () -> Unit) {
        rule.runOnIdle(work)
        rule.waitForIdle()
    }

    private inline fun <reified T : CameraScreen> on() = assertTrue("on ${run.screen.value}", run.screen.value is T)

    @Test
    fun `FR-50 the picture is one view from Ready to the last sign, and the camera is never asked for another`() {
        show()
        act { run.begin(listOf(SignId("sign-a"), SignId("sign-b"))) }
        act { run.allow() }
        on<CameraScreen.Ready>()
        val c = checkers.single()
        assertEquals(listOf("attach"), c.told.map { it.first })
        val picture = c.told.single().second
        val seen = { rule.runOnIdle { picture.isAttachedToWindow && picture.width > 0 } }
        assertTrue("on Ready", seen())
        act { run.startTry() }
        on<CameraScreen.Signing>()
        assertTrue("in the try", seen())
        act { answer.complete(CheckAnswer.CannotSee(CannotSeeReason.NO_HAND)) }
        on<CameraScreen.Signing>()
        assertTrue("after no hand", seen())
        act { answer.complete(CheckAnswer.NotMatched(MissHint.MORE_LIGHT)) }
        on<CameraScreen.Missed>()
        assertFalse("the missed screen draws no picture", seen())
        act { run.tryAgain() }
        on<CameraScreen.Signing>()
        assertTrue("in the second try", seen())
        act { answer.complete(CheckAnswer.Matched) }
        on<CameraScreen.Passed>()
        act { run.next() }
        on<CameraScreen.Ready>()
        assertTrue("on the next sign", seen())
        assertEquals("one view, asked for once and never handed back", listOf("attach" to picture), c.told)
        assertEquals(1, checkers.size)
    }

    @Test
    fun `FR-54 the view is handed back on Skip, on leaving and in the background, and the next start draws its own checker`() {
        show()
        for ((name, leave) in listOf("skip" to run::skip, "leave" to run::reset, "background" to { background.tryEmit(Unit); Unit })) {
            act { run.begin(listOf(SignId("sign-a"))) }
            if (run.screen.value is CameraScreen.Permission) act { run.allow() }
            act { run.startTry() }
            on<CameraScreen.Signing>()
            val c = checkers.last()
            act(leave)
            assertEquals(name, listOf("attach", "detach"), c.told.map { it.first })
            assertEquals(name, 1, c.told.map { it.second }.distinct().size)
            assertTrue(name, held.last().base.stops > 0)
            assertFalse(name, rule.runOnIdle { c.told[0].second.isAttachedToWindow })
        }
        assertEquals(3, checkers.size)
    }
}
