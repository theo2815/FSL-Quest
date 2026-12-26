package ph.fslquest.app.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.CameraRun
import ph.fslquest.app.features.session.CameraScreens
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Miss
import ph.fslquest.app.features.session.SignCheckReadyScreen
import ph.fslquest.app.features.session.SignCheckReadyState
import ph.fslquest.app.features.session.SignMissedScreen
import ph.fslquest.app.features.session.SignMissedState
import ph.fslquest.app.features.session.SignPassedState
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.features.session.SigningScreen
import ph.fslquest.app.features.session.SigningState
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.SignId
import ph.fslquest.core.engine.Activity
import ph.fslquest.data.Lang
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.createUnavailableChecker
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.Tokens

/** The dark room's message on the camera screens (dark-room-message-2; FR-45, FR-50, FR-51, NFR-25). No camera: the picture is a plain dark box. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class DarkRoomTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val words = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
    private val header = Header(TextKeys.s10_l1, part = 2)
    private val sign = SignRef(SignId("sign-a"), "Letter A")

    private val ready = SignCheckReadyState(header, Count(1, 3), sign, tries = Count(1, 3), tooDark = true)
    private val signing = SigningState(header, Count(1, 3), sign, tries = Count(1, 3), tooDark = true)
    private val missed = SignMissedState(header, Count(1, 3), sign, Miss(Count(2, 3), MissHint.MORE_LIGHT), tooDark = true)

    private data class Look(val lang: Lang, val width: Int, val scale: Float) {
        override fun toString() = "${lang.code}-$width${if (scale > 1f) "-text200" else ""}"
    }

    private val looks = Lang.entries.flatMap { listOf(Look(it, 360, 1f), Look(it, 360, 2f), Look(it, 1024, 1f), Look(it, 1040, 1f)) } // 1024 is rounded to a little less here: one column

    @Test
    fun `FR-50 the message never covers the middle of the picture, the tags or the strip, and Start and Skip still work, also at 200 percent text`() {
        var look by mutableStateOf(looks[0])
        var name by mutableStateOf("ready")
        var dark by mutableStateOf(true)
        val taps = mutableListOf<String>()
        val picture: @Composable () -> Unit = { Box(Modifier.fillMaxSize().background(Tokens.cText)) }
        rule.setContent {
            val text = words.inLang(look.lang)
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(look.width.dp, 800.dp)) then DeviceConfigurationOverride.FontScale(look.scale)) {
                FslTheme(paused = true) {
                    CompositionLocalProvider(LocalNumbers provides numbers) {
                        val skip = { taps += "skip" }
                        key(look, name) { // each look starts at the top of its page
                            if (name == "ready") SignCheckReadyScreen(ready.copy(tooDark = dark), text, {}, { taps += "start" }, skip, preview = picture)
                            else SigningScreen(signing.copy(tooDark = dark), text, {}, skip, preview = picture)
                        }
                    }
                }
            }
        }
        val wrong = mutableListOf<String>()
        for (screen in listOf("ready", "signing")) for (now in looks) {
            rule.runOnIdle { look = now; name = screen; dark = false }
            rule.waitForIdle()
            val without = bounds("camera-picture").height
            val keys = if (screen == "ready") listOf(TextKeys.btn_start, TextKeys.btn_skip) else listOf(TextKeys.btn_skip)
            rule.runOnIdle { dark = true }
            rule.waitForIdle()
            val text = words.inLang(now.lang)
            val inView = keys.filter { rule.onNodeWithText(text.t(it)).isDisplayed() } // before any scroll
            val where = "$screen-$now"
            rule.onNodeWithText(text.t(TextKeys.cam_dark), useUnmergedTree = true).performScrollTo()
            val frame = bounds("camera-picture")
            val bubble = bounds("live-bubble")
            save(where)
            if (!(bubble.bottom < frame.center.y || bubble.top > frame.center.y)) wrong += "$where: covers the middle, $bubble in $frame"
            if (bubble.top < frame.top || bubble.bottom > frame.bottom) wrong += "$where: outside the frame, $bubble in $frame"
            val strip = if (screen == "ready") text.t(TextKeys.cam_guide) else text.t(TextKeys.s20_now, Slots.sign to sign.word)
            for (other in listOf(text.t(TextKeys.cam_mirror), text.t(TextKeys.cam_try1, Slots.n to 1, Slots.total to 3), strip)) {
                val at = rule.onAllNodes(hasText(other), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
                if (at.any { it.overlaps(bubble) }) wrong += "$where: covers \"$other\""
            }
            // In one wide column the signing picture fills the first screen, with or without the message: there Skip needs a scroll.
            if (inView != keys && !(screen == "signing" && now.width == 1024)) wrong += "$where: not in view without a scroll: ${keys - inView.toSet()}"
            if (now.scale == 1f && frame.height != without) wrong += "$where: the frame grew from $without to ${frame.height}"
            taps.clear()
            for (key in keys) rule.onNodeWithText(text.t(key)).also { if (now.scale == 1f && screen == "signing") it.performScrollTo() } // at 200% text the frame pins them (PinnedButtonsTest)
                .assertIsDisplayed().performClick()
            if (taps != (if (screen == "ready") listOf("start", "skip") else listOf("skip"))) wrong += "$where: tapped $taps"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun `FR-51 TalkBack hears the message once, on the screen it came on, and again only after it was gone`() {
        val run = CameraRun({ createUnavailableChecker() }, numbers, Activity.LESSON, MainScope(), emptyFlow()) {}
        var view: CameraView by mutableStateOf(CameraView.Ready(ready.copy(tooDark = false)))
        rule.setContent { FslTheme { CompositionLocalProvider(LocalNumbers provides numbers) { CameraScreens(view, run, words, onClose = {}) } } }
        rule.onNodeWithTag("live-bubble", useUnmergedTree = true).assertDoesNotExist()
        fun spokenOn(next: CameraView): Boolean {
            rule.runOnIdle { view = next }
            rule.waitForIdle()
            rule.onNodeWithText(words.t(TextKeys.cam_dark), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            return SemanticsProperties.LiveRegion in rule.onNodeWithTag("live-bubble", useUnmergedTree = true).fetchSemanticsNode().config
        }
        val all = listOf(CameraView.Ready(ready), CameraView.Signing(signing), CameraView.Missed(missed), CameraView.Signing(signing))
        assertEquals("a try in the dark", listOf(true, false, false, false), all.map(::spokenOn))
        rule.runOnIdle { view = CameraView.Passed(SignPassedState(header, Count(1, 3), sign, cameraOn = true)) }
        assertTrue("it is new again after a screen without it", spokenOn(CameraView.Ready(ready)))
    }

    @Test
    fun `FR-51 with the message on, the strip's too-dark line is not spoken as well`() {
        var state by mutableStateOf(signing.copy(reason = CannotSeeReason.TOO_DARK))
        rule.setContent { FslTheme { SigningScreen(state, words, {}, {}) } }
        fun spoken() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion), useUnmergedTree = true).fetchSemanticsNodes().size
        rule.onNodeWithText(words.t(TextKeys.s20b_alert_toodark), useUnmergedTree = true).assertExists()
        assertEquals("the message alone", 1, spoken())
        rule.runOnIdle { state = state.copy(tooDark = false) }
        assertEquals("with no message the strip speaks, as before", 1, spoken())
    }

    @Test
    fun `FR-54 no message once the camera is off`() {
        val off = header.copy(cameraOff = true)
        var screen: @Composable () -> Unit by mutableStateOf({ SignCheckReadyScreen(ready.copy(header = off), words, {}, {}, {}) })
        rule.setContent { FslTheme { screen() } }
        rule.onAllNodesWithTag("live-bubble", useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals(0, it.size) }
        rule.runOnIdle { screen = { SigningScreen(signing.copy(header = off, cameraOn = false), words, {}, {}) } }
        rule.onAllNodesWithTag("live-bubble", useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    private fun bounds(tag: String): Rect = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().let { n ->
        Rect(n.positionInRoot, Size(n.size.width.toFloat(), n.size.height.toFloat())) // unclipped: a part can be scrolled away
    }

    /** With REVIEW=<task> set, each look goes into review/<task>/android/, as the gallery's pictures. */
    private fun save(name: String) {
        val task = System.getenv("REVIEW").orEmpty().ifEmpty { return }
        val dir = File("../../review/$task/android").apply { mkdirs() }
        File(dir, "dark-$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
