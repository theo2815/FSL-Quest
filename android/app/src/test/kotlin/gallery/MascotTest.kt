package ph.fslquest.app.gallery

import android.graphics.BitmapFactory
import android.graphics.Color
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MascotBody
import ph.fslquest.ui.MascotFace
import ph.fslquest.ui.theme.FslTheme

/**
 * Bao on Android (CH-11C), the twin of the bao tests in web/tests/gallery.spec.ts: every still, portrait, the waterline
 * and the travel sheets are packaged in the app and transparent; the Mascot gallery draws every body and every mood;
 * Hello, Hooray and Wait play once with full motion and Blink is one brief frame; under reduced motion nothing moves and
 * Blink never shows; with Bao hidden the words and the action beside him stay and work (NFR-23, NFR-27).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class MascotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val assets get() = rule.activity.assets
    private fun json(path: String) = JSONObject(assets.open(path).bufferedReader().use { it.readText() })
    private val art by lazy { json("bao/catalog.json").getJSONObject("assets") }
    private fun JSONObject.keyList() = keys().asSequence().toList()
    private fun JSONObject.valueList() = keyList().map { getString(it) }

    @Test
    fun `every still, portrait, waterline and travel sheet is packaged and transparent`() {
        val stills = art.getJSONObject("bodies").valueList() + art.getJSONObject("faces").valueList() +
            art.getJSONObject("travel").getJSONObject("swim").getString("waterline")
        assertEquals(21, stills.size)
        for (svg in stills) {
            val png = "bao/android/${svg.removeSuffix(".svg")}.png"
            val b = assets.open(png).use(BitmapFactory::decodeStream)
            assertTrue("$png is see-through around Bao", b.hasAlpha() && Color.alpha(b.getPixel(0, 0)) == 0)
            assertTrue("$png shows Bao", (0 until b.width).any { x -> Color.alpha(b.getPixel(x, b.height / 2)) == 255 })
        }
        for (kind in listOf("walk", "swim")) {
            val t = art.getJSONObject("travel").getJSONObject(kind)
            val cycle = json("bao/${t.getString("cycle")}")
            val sheet = assets.open("bao/${t.getString("sheet")}").use(BitmapFactory::decodeStream)
            assertEquals("$kind sheet width", cycle.getInt("frames") * cycle.getInt("frameWidth"), sheet.width)
            assertTrue("$kind sheet is see-through", sheet.hasAlpha() && Color.alpha(sheet.getPixel(0, 0)) == 0)
        }
    }

    private fun show(reduced: Boolean, character: Boolean = true) {
        // As the phone's "Remove animations" sets it; FslTheme reads it once.
        Settings.Global.putFloat(rule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (reduced) 0f else 1f)
        val text = Text.fromAssets(assets, Lang.EN)
        rule.mainClock.autoAdvance = false
        // A window tall enough for the whole entry, so every Bao can be pictured (as the gallery's review pictures do).
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(360.dp, 3000.dp))) {
                FslTheme { EntryView(entries.first { it.path == "ui/Mascot" }, text, character) { { } } }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun baos() = rule.onAllNodesWithTag("mascot", useUnmergedTree = true)
    private fun faces() = baos().fetchSemanticsNodes().mapNotNull { it.config.getOrNull(MascotFace) }

    /** The gallery's Bao with [body] and a portrait (a use), as a picture. */
    private fun picture(body: String): IntArray {
        val i = baos().fetchSemanticsNodes().indexOfFirst { it.config.getOrNull(MascotBody) == body && it.config.getOrNull(MascotFace) != null }
        return baos()[i].captureToImage().toPixelMap().buffer
    }

    @Test
    fun `the gallery draws every body and a portrait for every mood`() {
        show(reduced = true)
        val drawn = baos().fetchSemanticsNodes()
        assertEquals(art.getJSONObject("bodies").keyList().toSet(), drawn.mapNotNull { it.config.getOrNull(MascotBody) }.toSet())
        assertEquals(art.getJSONObject("faces").keyList().toSet() - "blink", faces().toSet())
    }

    @Test
    fun `Hello, Hooray and Wait play once with full motion, and Blink is one brief frame`() {
        show(reduced = false)
        val moving = listOf("hello" to 360L, "hooray" to 320L, "wait" to 540L) // each cue's furthest point
        val still = moving.associate { (body, _) -> body to picture(body) }
        // Frame by frame on the test clock, which counts the time itself (a step is one 16 ms frame).
        val start = rule.mainClock.currentTime
        var blinkMs = 0L
        val mid = mutableMapOf<String, IntArray>()
        while (rule.mainClock.currentTime - start < 1500) {
            val now = rule.mainClock.currentTime - start
            for ((body, at) in moving) if (body !in mid && now >= at) mid[body] = picture(body)
            val blinking = "blink" in faces()
            rule.mainClock.advanceTimeByFrame()
            if (blinking) blinkMs += rule.mainClock.currentTime - start - now
        }
        for ((body, _) in moving) {
            assertTrue("$body moves", !still.getValue(body).contentEquals(mid.getValue(body)))
            assertTrue("$body plays once and is still again", still.getValue(body).contentEquals(picture(body)))
        }
        assertTrue("Blink shows", blinkMs > 0)
        assertTrue("Blink is brief: $blinkMs ms of 900", blinkMs <= 900 / 4)
        assertTrue("the open eyes are back after Blink", "blink" !in faces() && "happy" in faces())
    }

    @Test
    fun `with reduced motion the body and face stay still from the first paint`() {
        show(reduced = true)
        val first = picture("hello")
        repeat(100) {
            assertTrue("Blink never shows under reduced motion", "blink" !in faces())
            rule.mainClock.advanceTimeByFrame()
        }
        assertTrue("Hello stays still", first.contentEquals(picture("hello")))
    }

    @Test
    fun `with Bao hidden the words and the action beside him still work`() {
        show(reduced = true, character = false)
        assertEquals(0, baos().fetchSemanticsNodes().size)
        val text = Text.fromAssets(assets, Lang.EN)
        rule.onNodeWithText(text.t(TextKeys.s35b_ins), useUnmergedTree = true).assertExistsAndShown()
        val button = rule.onNodeWithText(text.t(TextKeys.btn_tryagain))
        assertNotEquals(null, button.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick))
        button.performClick()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsAndShown() =
        assertTrue(fetchSemanticsNode().size.height > 0)
}
