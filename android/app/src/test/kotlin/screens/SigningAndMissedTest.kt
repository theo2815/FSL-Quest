package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.CheckerLoadingScreen
import ph.fslquest.app.features.session.CheckerLoadingState
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Miss
import ph.fslquest.app.features.session.SignCheckReadyScreen
import ph.fslquest.app.features.session.SignCheckReadyState
import ph.fslquest.app.features.session.SignMissedScreen
import ph.fslquest.app.features.session.SignMissedState
import ph.fslquest.app.features.session.SignPassedScreen
import ph.fslquest.app.features.session.SignPassedState
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.features.session.SigningScreen
import ph.fslquest.app.features.session.SigningState
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.SignId
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.MissHint
import ph.fslquest.ui.theme.FslTheme

/** The Signing and Missed screens of Sign Check (S3-23b). No camera: the frame is a plain box. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class SigningAndMissedTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val sign = SignRef(SignId("sign-a"), "Letter A")
    private val slot = Slots.sign to "Letter A"

    @Test
    fun `FR-51 signing screen shows each CannotSeeReason with its own line and no try used`() {
        val keys = mapOf(
            CannotSeeReason.NO_HAND to TextKeys.s20b_alert_nohand,
            CannotSeeReason.PARTLY_OUT to TextKeys.s20b_alert_partlyout,
            CannotSeeReason.TOO_DARK to TextKeys.s20b_alert_toodark,
            CannotSeeReason.TOO_FAR to TextKeys.s20b_alert_toofar,
        )
        assertEquals("four different lines", CannotSeeReason.entries.size, keys.values.map { text.t(it) }.toSet().size)
        var state by mutableStateOf(signing)
        showSigning { state }
        for (reason in CannotSeeReason.entries) {
            rule.runOnIdle { state = signing.copy(reason = reason) }
            for (key in listOf(keys.getValue(reason), TextKeys.cam_notry, TextKeys.s20b_ins)) shown(text.t(key))
            gone(text.t(TextKeys.s20_now, slot))
        }
    }

    @Test
    fun `F-472 the live picture is not built again when the checker cannot see the hands, and goes with the camera`() {
        val seen = mutableListOf<String>()
        var state by mutableStateOf(signing)
        showSigning(preview = { DisposableEffect(Unit) { seen += "on"; onDispose { seen += "off" } } }) { state }
        for (reason in listOf(CannotSeeReason.NO_HAND, null, CannotSeeReason.TOO_DARK)) rule.runOnIdle { state = signing.copy(reason = reason) }
        rule.runOnIdle { assertEquals(listOf("on"), seen) }
        rule.runOnIdle { state = signing.copy(cameraOn = false) }
        rule.runOnIdle { assertEquals(listOf("on", "off"), seen) }
    }

    @Test
    fun `FR-54 every screen that shows while the camera runs says Camera on, and the passed screen only then`() {
        val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
        val header = signing.header
        val passed = SignPassedState(header, signing.count, sign)
        val whileOn = mapOf<String, @Composable () -> Unit>(
            "ready" to { SignCheckReadyScreen(SignCheckReadyState(header, signing.count, sign, signing.tries), text, {}, {}, {}) },
            "signing" to { SigningScreen(signing, text, {}, {}) },
            "cannot see" to { SigningScreen(signing.copy(reason = CannotSeeReason.NO_HAND), text, {}, {}) },
            "missed" to { SignMissedScreen(missed(Miss(Count(2, 3), MissHint.MORE_LIGHT)), text, {}, {}, {}) },
            "only skip left" to { SignMissedScreen(missed(Miss(Count(6, 6), MissHint.MORE_LIGHT, onlySkip = true)), text, {}, {}, {}) },
            "passed" to { SignPassedScreen(passed.copy(cameraOn = true), text, {}, {}, {}) },
        )
        var screen by mutableStateOf(whileOn.getValue("ready"))
        rule.setContent { FslTheme { CompositionLocalProvider(LocalNumbers provides numbers) { screen() } } }
        for ((name, one) in whileOn) {
            rule.runOnIdle { screen = one }
            val marks = rule.onAllNodesWithText(text.t(TextKeys.cam_on), useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals(name, 1, marks.size)
        }
        shown(text.t(TextKeys.cam_on))
        rule.runOnIdle { screen = { SignPassedScreen(passed, text, {}, {}, {}) } }
        gone(text.t(TextKeys.cam_on))
    }

    @Test
    fun `FR-54 the top bar and the camera frame say Camera off together`() {
        val header = signing.header.copy(cameraOff = true)
        val whileOff = mapOf<String, @Composable () -> Unit>(
            "loading" to { CheckerLoadingScreen(CheckerLoadingState(header), text, {}, {}, {}) },
            "ready" to { SignCheckReadyScreen(SignCheckReadyState(header, signing.count, sign, signing.tries), text, {}, {}, {}) },
            "signing" to { SigningScreen(signing.copy(header = header, cameraOn = false), text, {}, {}) },
            "missed" to { SignMissedScreen(missed(Miss(Count(6, 6), MissHint.MORE_LIGHT, onlySkip = true)).copy(header = header), text, {}, {}, {}) },
        )
        var screen by mutableStateOf(whileOff.getValue("loading"))
        rule.setContent { FslTheme { screen() } }
        for ((name, one) in whileOff) {
            rule.runOnIdle { screen = one }
            val said = listOf(TextKeys.cam_off, TextKeys.cam_on).map { rule.onAllNodesWithText(text.t(it), useUnmergedTree = true).fetchSemanticsNodes().size }
            assertEquals(name, listOf(2, 0), said)
        }
    }

    @Test
    fun `FR-54 signing screen with cameraOn false shows Camera off`() {
        showSigning { signing.copy(cameraOn = false) }
        shown(text.t(TextKeys.cam_off))
        shown(text.t(TextKeys.s16_f3))
        gone(text.t(TextKeys.cam_on))
    }

    @Test
    fun `signing screen shows the sign asked for in the strip and no clock`() {
        showSigning { signing }
        shown(text.t(TextKeys.s20_now, slot))
        shown(text.t(TextKeys.s20_ins, slot))
        gone(text.t(TextKeys.s20_time, Slots.s to 2))
    }

    @Test
    fun `FR-52 sign missed screen shows each MissHint with its own line`() {
        val keys = mapOf(
            MissHint.MORE_LIGHT to TextKeys.s22_hint_light,
            MissHint.MOVE_CLOSER_OR_FARTHER to TextKeys.s22_hint_distance,
            MissHint.SIGN_SLOWER to TextKeys.s22_hint_slower,
        )
        var state by mutableStateOf(missed(Miss(tries = Count(2, 3), hint = MissHint.MORE_LIGHT)))
        showMissed { state }
        for (hint in MissHint.entries) {
            rule.runOnIdle { state = missed(Miss(tries = Count(2, 3), hint = hint)) }
            shown("${text.t(TextKeys.s22_hint_label)} ${text.t(keys.getValue(hint))}") // a Note reads its head and its words as one line
            shown(text.t(TextKeys.s22_miss, slot))
        }
    }

    @Test
    fun `FR-44 sign missed screen with onlySkip true draws Skip for now and hides Try again and tries`() {
        showMissed { missed(Miss(tries = Count(6, 6), hint = MissHint.SIGN_SLOWER, onlySkip = true)) }
        shown(text.t(TextKeys.btn_skip))
        shown(text.t(TextKeys.cam_skiponly))
        gone(text.t(TextKeys.btn_tryagain))
        gone(text.t(TextKeys.cam_try1, Slots.n to 6, Slots.total to 6))
    }

    @Test
    fun `F-418 sign missed replay screen forwards photoPath into SignerBox`() {
        showMissed { missed(null).copy(photoPath = "media/alphabet/a.webp") }
        val demo = rule.onNodeWithContentDescription(text.t(TextKeys.s19_demo, slot), useUnmergedTree = true).fetchSemanticsNode()
        assertFalse(demo.boundsInRoot.isEmpty)
    }

    private val signing = SigningState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), sign, tries = Count(1, 3))

    private fun missed(miss: Miss?) = SignMissedState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), sign, miss)

    private fun showSigning(preview: (@Composable () -> Unit)? = null, state: () -> SigningState) =
        rule.setContent { FslTheme { SigningScreen(state(), text, onClose = {}, onSkip = {}, preview = preview) } }

    private fun showMissed(state: () -> SignMissedState) {
        val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
        rule.setContent {
            FslTheme { CompositionLocalProvider(LocalNumbers provides numbers) { SignMissedScreen(state(), text, onClose = {}, onTryAgain = {}, onSkip = {}) } }
        }
    }

    private fun shown(words: String) {
        rule.onNodeWithText(words, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    private fun gone(words: String) {
        rule.onAllNodesWithText(words, useUnmergedTree = true).assertCountEquals(0)
    }
}
