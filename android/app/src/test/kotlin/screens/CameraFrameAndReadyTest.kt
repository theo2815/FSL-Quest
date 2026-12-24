package ph.fslquest.app.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.SignCheckReadyScreen
import ph.fslquest.app.features.session.SignCheckReadyState
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.Tokens

/** The camera frame's picture slot and the Ready screen (S3-23a). No camera: the picture is a plain box. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class CameraFrameAndReadyTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    @Test
    fun `FR-50 camera frame renders preview slot mirrored and strip text unmirrored`() {
        var mirrored by mutableStateOf(true)
        rule.setContent {
            FslTheme {
                CameraFrame(
                    CameraState.READY, "Hold", "Camera on", Modifier.testTag("frame"), mirror = "Mirror view", mirrorPreview = mirrored,
                    preview = {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(Alignment.CenterStart).background(Tokens.cAction))
                        }
                    },
                )
            }
        }
        val frame = bounds("frame")
        val picture = bounds("camera-picture")
        assertTrue("$picture lies in $frame", !picture.isEmpty && picture.left >= frame.left && picture.top >= frame.top && picture.right <= frame.right && picture.bottom <= frame.bottom)
        assertEquals("mirrored: the start half shows on the right", false to true, halves())
        for (words in listOf("Hold", "Mirror view")) assertFalse(words, rule.onNodeWithText(words, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.isEmpty)
        val strip = rule.onNodeWithText("Hold", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("the strip sits at the bottom", strip.top > frame.center.y)

        rule.runOnIdle { mirrored = false }
        rule.waitForIdle()
        assertEquals("not mirrored: the start half stays on the left", true to false, halves())
        assertEquals("the words never turn", strip, rule.onNodeWithText("Hold", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun `FR-51 ready screen with handsSeen true uses HANDS_SEEN frame and cam_handsSeen text`() {
        show(ready.copy(handsSeen = true))
        rule.onNodeWithText(text.t(TextKeys.cam_handsSeen), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNode(hasTestTag("status=hands-seen") and hasAnyDescendant(hasTestTag("icon")), useUnmergedTree = true).assertExists()
    }

    @Test
    fun `ready screen with handsSeen false uses READY frame and cam_guide text`() {
        show(ready)
        rule.onNodeWithText(text.t(TextKeys.cam_guide), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithTag("status=hands-seen", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `F-418 ready screen forwards photoPath into SignerBox`() {
        show(ready.copy(photoPath = "media/alphabet/a.webp"))
        val demo = rule.onNodeWithContentDescription(text.t(TextKeys.s19_demo, Slots.sign to "Letter A"), useUnmergedTree = true).fetchSemanticsNode()
        assertFalse(demo.boundsInRoot.isEmpty)
    }

    private val ready = SignCheckReadyState(Header(TextKeys.s10_l1, part = 2), Count(1, 3), SignRef(SignId("sign-a"), "Letter A"), tries = Count(1, 3))

    private fun show(state: SignCheckReadyState) = rule.setContent { FslTheme { SignCheckReadyScreen(state, text, onClose = {}, onStart = {}, onSkip = {}) } }

    private fun bounds(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Whether the left and the right half of the picture show the action colour, at mid height, clear of the tags and the strip. */
    private fun halves(): Pair<Boolean, Boolean> {
        val map = rule.onNodeWithTag("camera-picture", useUnmergedTree = true).captureToImage().toPixelMap()
        return (map[map.width / 4, map.height / 2] == Tokens.cAction) to (map[map.width * 3 / 4, map.height / 2] == Tokens.cAction)
    }
}
