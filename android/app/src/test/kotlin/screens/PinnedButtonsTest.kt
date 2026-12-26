package ph.fslquest.app.screens

import android.graphics.Bitmap
import android.graphics.Insets
import android.view.WindowInsets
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.LocalNumbers
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Miss
import ph.fslquest.app.features.session.SignCheckReadyScreen
import ph.fslquest.app.features.session.SignCheckReadyState
import ph.fslquest.app.features.session.SignMissedScreen
import ph.fslquest.app.features.session.SignMissedState
import ph.fslquest.app.features.session.SigningScreen
import ph.fslquest.app.features.session.SigningState
import ph.fslquest.app.features.session.cameraPermissionScreenSamples
import ph.fslquest.app.features.session.cameraProblemScreenSamples
import ph.fslquest.app.features.session.checkerLoadingScreenSamples
import ph.fslquest.app.features.session.signCheckReadyScreenSamples
import ph.fslquest.app.features.session.signMissedScreenSamples
import ph.fslquest.app.features.session.signPassedScreenSamples
import ph.fslquest.app.features.session.signRef
import ph.fslquest.app.features.session.signingScreenSamples
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.all
import ph.fslquest.app.gallery.name
import ph.fslquest.app.gallery.tag
import ph.fslquest.data.Lang
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.MissHint
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.Tokens

/** With big text on a small upright phone the step's button and "Skip for now" of every camera screen stay in view at the
 *  bottom (pinned-start-skip-android; FR-45, NFR-25), the twin of the website's gallery test. No camera: the frame is a plain box. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class PinnedButtonsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val words = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private val numbers = RulesLoader.numbers(File("../../shared/rules/numbers.json").readText())
    private val header = Header(TextKeys.s10_l1, part = 2)

    private val picture: @Composable () -> Unit = { Box(Modifier.fillMaxSize().background(Tokens.cText)) } // stands for the live picture

    // Every camera screen the gallery has, then Ready and Signing with a picture, with light and in a dark room, and Missed in the dark.
    private val screens = listOf(
        cameraPermissionScreenSamples, cameraProblemScreenSamples, checkerLoadingScreenSamples, signCheckReadyScreenSamples,
        signingScreenSamples, signMissedScreenSamples, signPassedScreenSamples,
    ).flatMap { it.list } + listOf("light" to false, "dark" to true).flatMap { (room, dark) ->
        listOf(
            Sample("scr-19-$room") { text, _ ->
                SignCheckReadyScreen(SignCheckReadyState(header, Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), Count(1, 3), tooDark = dark), text, {}, {}, {}, preview = picture)
            },
            Sample("scr-20-$room") { text, _ ->
                SigningScreen(SigningState(header, Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), Count(1, 3), tooDark = dark), text, {}, {}, preview = picture)
            },
        )
    } + Sample("scr-22-dark") { text, _ ->
        SignMissedScreen(SignMissedState(header, Count(1, 3), text.signRef("sign-a", TextKeys.letter_a), Miss(Count(2, 3), MissHint.MORE_LIGHT), tooDark = true), text, {}, {}, {})
    }

    private var sample by mutableStateOf(screens[0])
    private var size by mutableStateOf(DpSize(360.dp, 800.dp))
    private var scale by mutableStateOf(2f)

    @Test fun `NFR-25 at 200 percent text the buttons stay in view on every camera screen (en)`() = inView(Lang.EN)
    @Test fun `NFR-25 at 200 percent text the buttons stay in view on every camera screen (fil)`() = inView(Lang.FIL)
    @Test fun `NFR-25 at 200 percent text the buttons stay in view on every camera screen (ceb)`() = inView(Lang.CEB)

    private fun inView(lang: Lang) {
        show(lang)
        val wrong = mutableListOf<String>()
        for (one in screens) {
            rule.runOnIdle { sample = one }
            rule.waitForIdle()
            val where = "${one.mockup}-${lang.code}"
            val scroll = page()
            val range = scroll.config[SemanticsProperties.VerticalScrollAxisRange]
            val end = range.maxValue()
            val d = scroll.layoutInfo.density.density
            for ((at, y) in listOf("top" to 0f, "middle" to end / 2, "end" to end)) {
                scrollTo(y)
                if (at != "middle") save("$where-text200-$at")
                val buttons = buttons()
                val page = box(page())
                val bottom = size.height.value * d - NAV * d // the phone's own bar
                if (buttons.last().tag() != "skip") wrong += "$where: Skip for now is not the last button"
                for (b in buttons) {
                    val r = box(b)
                    if (r.top < page.bottom - 1 || r.bottom > bottom + 1) wrong += "$where at the $at: ${b.name()} is not under the page and above the phone's bar, $r, page $page"
                    if (r.height / d < 47.5f) wrong += "$where: ${b.name()} is ${r.height / d} dp high"
                }
                val bar = box(node("camera-step"))
                if (bar.height / d >= size.height.value / 2) wrong += "$where: the buttons take ${bar.height / d} dp"
                // The frame is 4 to 3, 246 dp high here; it may grow with the words, never shrink, and all of it fits above the buttons.
                val camera = page().all().firstOrNull { it.tag() == "camera-picture" }
                if (camera != null && (box(camera).height > page.height || box(camera).height / d < 245)) wrong += "$where: the camera picture, ${box(camera).height / d} dp, is too small or does not fit above the buttons, ${page.height / d} dp"
                if (at == "end") for (n in page().all().filter { it.children.isEmpty() }) if (box(n).bottom > page.bottom + 1) wrong += "$where: cut at the end, ${n.name()}"
            }
            // A control that gets the focus while the page is scrolled away from it comes into view above the bar.
            for (n in page().all().filter { SemanticsActions.RequestFocus in it.config }) {
                scrollTo(if (box(n).center.y > box(page()).center.y) 0f else end)
                rule.runOnIdle { n.config[SemanticsActions.RequestFocus].action!!() }
                rule.waitForIdle()
                val r = box(n)
                val page = box(page())
                if (r.bottom > page.bottom + 1 || r.top < page.top - 1) wrong += "$where: focused and hidden, ${n.name()}"
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun `NFR-25 at normal text, on a wide screen and on a phone on its side the buttons keep their own place`() {
        sample = cameraPermissionScreenSamples.list[0]
        show(Lang.EN)
        for ((window, text) in listOf(DpSize(360.dp, 800.dp) to 1f, DpSize(320.dp, 800.dp) to 1f, DpSize(1024.dp, 800.dp) to 2f, DpSize(800.dp, 360.dp) to 2f)) {
            rule.runOnIdle { size = window; scale = text }
            rule.waitForIdle()
            assertEquals("$window at $text", 1, page().all().count { it.tag() == "skip" })
        }
        rule.runOnIdle { size = DpSize(360.dp, 800.dp); scale = 2f }
        rule.waitForIdle()
        assertEquals("pinned with big text", 0, page().all().count { it.tag() == "skip" })
    }

    private fun show(lang: Lang) {
        val text = words.inLang(lang)
        val bars = WindowInsets.Builder()
        rule.setContent {
            val d = LocalDensity.current.density
            val insets = WindowInsetsCompat.toWindowInsetsCompat(
                bars.setInsets(WindowInsets.Type.statusBars(), Insets.of(0, (STATUS * d).toInt(), 0, 0))
                    .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, (NAV * d).toInt())).build(),
            )
            DeviceConfigurationOverride(
                // The insets outermost: they draw in a view of their own, which does not follow a later change of size or text.
                DeviceConfigurationOverride.WindowInsets(insets) then DeviceConfigurationOverride.WindowSize(size) then DeviceConfigurationOverride.FontScale(scale),
            ) {
                FslTheme(paused = true) { CompositionLocalProvider(LocalNumbers provides numbers) { Box(Modifier.fillMaxSize().testTag("entry")) { key(sample) { sample.draw(text) { {} } } } } }
            }
        }
    }

    private fun node() = node("entry")
    private fun node(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
    private fun page() = node().all().first { SemanticsProperties.VerticalScrollAxisRange in it.config }
    private fun buttons() = node("camera-step").all().filter { SemanticsActions.OnClick in it.config }
    private fun box(n: SemanticsNode) = Rect(n.positionInRoot, Size(n.size.width.toFloat(), n.size.height.toFloat())) // unclipped

    private fun scrollTo(y: Float) {
        val n = page()
        val now = n.config[SemanticsProperties.VerticalScrollAxisRange].value()
        rule.runOnIdle { n.config[SemanticsActions.ScrollBy].action!!(0f, y - now) }
        rule.waitForIdle()
    }

    /** With REVIEW=<task> set, each look goes into review/<task>/android/, as the gallery's pictures. */
    private fun save(name: String) {
        val task = System.getenv("REVIEW").orEmpty().ifEmpty { return }
        val dir = File("../../review/$task/android").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { rule.onNodeWithTag("entry", useUnmergedTree = true).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        /** The phone's own bars, in dp: three-button navigation is the tallest. */
        const val STATUS = 24
        const val NAV = 48
    }
}
