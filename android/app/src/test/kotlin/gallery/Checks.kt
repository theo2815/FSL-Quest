package ph.fslquest.app.gallery

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.theme.FslTheme
import java.io.File

// The checks that run on every gallery entry (UI build plan § Checks a machine runs; UB-10), the twin of
// web/tests/gallery-checks.ts. Each returns the problems it found: an empty list is a pass. GalleryChecksTest runs them
// on every entry in the 3 languages; GallerySelfTest proves each one on the Good and the Bad fixture.

val CHECKS = listOf("accessibility", "overflow", "targets", "status", "skip", "no-character", "motion")

/** The phone every check starts on; Robolectric's own window (see the tests' @Config). */
const val PHONE = "w360dp-h800dp-xxhdpi"
private val WIDTHS = listOf(320, 360, 600, 1024, 1920)
private const val HEIGHT = 800

typealias Rule = AndroidComposeTestRule<*, ComponentActivity>

/** Shows one entry and runs every check on it. Call once per test (Compose allows one setContent per test). */
fun runChecks(rule: Rule, entry: Entry, lang: Lang): Map<String, List<String>> = Checker(rule, entry, lang).run()

private class Checker(val rule: Rule, val entry: Entry, val lang: Lang) {
    var size by mutableStateOf<DpSize?>(null) // null: the window itself, no override
    var scale by mutableStateOf(1f)
    var character by mutableStateOf(true)
    lateinit var text: Text

    fun run(): Map<String, List<String>> {
        // Reduced motion, as the phone's "Remove animations" sets it; FslTheme reads it once.
        Settings.Global.putFloat(rule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        text = Text.fromAssets(rule.activity.assets, lang)
        rule.mainClock.autoAdvance = false // so a looping animation runs, and the motion check can see it
        rule.setContent {
            val window = size?.let { DeviceConfigurationOverride.WindowSize(it) then DeviceConfigurationOverride.FontScale(scale) }
            DeviceConfigurationOverride(window ?: DeviceConfigurationOverride.FontScale(scale)) {
                FslTheme { EntryView(entry, text, character) { { } } }
            }
        }
        val found = linkedMapOf("motion" to motion())
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        found["status"] = status()
        found["skip"] = skip()
        found["accessibility"] = accessibility()
        found["targets"] = targets()
        found["overflow"] = overflow()
        pictures()
        found["no-character"] = noCharacter()
        return found
    }

    fun entryNode() = rule.onNodeWithTag("entry", useUnmergedTree = true).fetchSemanticsNode()
    fun nodes() = entryNode().let { it.all() - it }
    fun at(width: Int, textScale: Float = 1f, height: Int = HEIGHT) {
        size = DpSize(width.dp, height.dp); scale = textScale; rule.waitForIdle()
    }

    // Under reduced motion nothing still moves (NFR-27): the picture a moment later must be the same.
    fun motion(): List<String> {
        rule.mainClock.advanceTimeBy(2000) // let what plays once finish
        val before = capture()
        rule.mainClock.advanceTimeBy(250)
        val after = capture()
        val i = before.buffer.indices.firstOrNull { before.buffer[it] != after.buffer[it] } ?: return emptyList()
        val density = entryNode().layoutInfo.density.density
        return listOf("something still moves under reduced motion, near %d by %d dp".format(
            ((i % before.width) / density).toInt(), ((i / before.width) / density).toInt()))
    }

    fun capture() = rule.onNodeWithTag("entry", useUnmergedTree = true).captureToImage().toPixelMap()

    // A state is shown with an icon and with words, so it reads without colour (NFR-26).
    fun status() = nodes().filter { it.tag().let { t -> t == "status" || t?.startsWith("status=") == true } }.flatMap { n ->
        listOfNotNull(
            if (n.all().none { it.tag() == "icon" }) "${n.tag()} has no icon" else null,
            if (!Regex("""\p{L}""").containsMatchIn(n.words())) "${n.tag()} has no words" else null,
        )
    }

    // Every camera step shows a working "Skip for now", in the entry's language, with no off state (FR-45, NFR-28).
    fun skip(): List<String> {
        val words = text.t(TextKeys.btn_skip)
        return nodes().filter { it.tag() == "camera-step" }.mapIndexedNotNull { i, step ->
            val which = "camera step ${i + 1}"
            // Scrolled into view first, as the website's check does (its trial click): a step below the fold still counts,
            // a skip that is cut away or has no size does not (UB-20).
            val button = step.all().firstOrNull { it.tag() == "skip" }?.let { found ->
                val node = rule.onNode(SemanticsMatcher("skip ${found.id}") { it.id == found.id }, useUnmergedTree = true)
                runCatching { node.performScrollTo() }
                node.fetchSemanticsNode()
            }
            when {
                button == null -> "$which has no \"Skip for now\""
                button.boundsInRoot.isEmpty -> "$which: \"Skip for now\" is not visible"
                SemanticsProperties.Disabled in button.config -> "$which: \"Skip for now\" is off"
                SemanticsActions.OnClick !in button.config -> "$which: \"Skip for now\" cannot be tapped"
                words !in button.words() -> "$which: the skip button does not say \"$words\""
                else -> null
            }
        }
    }

    // The Accessibility Test Framework (labels, contrast, touch targets, reading order), through Roborazzi: Compose's own
    // runner skips under Robolectric. On the window itself, so its touch-target sums use the real density.
    fun accessibility(): List<String> {
        size = null; scale = 1f; rule.waitForIdle()
        return try {
            rule.onRoot().checkRoboAccessibility(
                roborazziATFAccessibilityCheckOptions = RoborazziATFAccessibilityCheckOptions(
                    checker = RoborazziATFAccessibilityChecker(preset = AccessibilityCheckPreset.LATEST),
                    failureLevel = RoborazziATFAccessibilityChecker.CheckLevel.Warning,
                ),
            )
            emptyList()
        } catch (e: Throwable) {
            listOf((e.message ?: e.toString()).replace(Regex("""\s+"""), " ").trim())
        }
    }

    // Every control is at least 48 by 48 dp on a phone (NFR-27).
    fun targets(): List<String> {
        at(360)
        return nodes().filter { SemanticsActions.OnClick in it.config }.mapNotNull { n ->
            val d = n.layoutInfo.density.density
            val w = n.size.width / d
            val h = n.size.height / d
            if (w + 0.5f < 48 || h + 0.5f < 48) "${n.name()} is ${w.toInt()} by ${h.toInt()} dp" else null
        }
    }

    // Nothing goes past the side, scrolls sideways or is cut off, at every width and at 200% text (NFR-25, NFR-37).
    fun overflow(): List<String> {
        val found = mutableListOf<String>()
        for ((width, textScale) in WIDTHS.map { it to 1f } + (320 to 2f)) {
            at(width, textScale)
            val where = if (textScale == 1f) "$width dp" else "$width dp at 200% text"
            val root = entryNode()
            val d = root.layoutInfo.density.density
            val (left, right) = root.positionInRoot.x to root.positionInRoot.x + root.size.width
            for (n in root.all() - root) {
                val x = n.positionInRoot.x
                if (x < left - 1 || x + n.size.width > right + 1) found += "$where: ${n.name()} goes past the side (${(n.size.width / d).toInt()} dp wide)"
                if ((n.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.maxValue?.invoke() ?: 0f) > 0f) found += "$where: ${n.name()} scrolls sideways"
                if (n.layout()?.cutOff(n.size.width) == true) found += "$where: text cut off: ${n.name()}"
            }
        }
        return found.distinct()
    }

    // With the character hidden, an instruction is still in view (NFR-23). For every screen, and every entry with a
    // character or an instruction.
    fun noCharacter(): List<String> {
        if (entry.kind != Kind.SCREEN && nodes().none { it.tag() == "mascot" || it.tag() == "instruction" }) return emptyList()
        at(360)
        character = false
        rule.waitForIdle()
        val all = nodes()
        return listOfNotNull(
            if (all.any { it.tag() == "mascot" }) "the character still shows with the character switched off" else null,
            if (all.none { it.tag() == "instruction" && it.size.height > 0 }) "no instruction is in view with the character hidden" else null,
        ).also { character = true }
    }

    /** Pictures for the review folder, when REVIEW=<task> is set: 360 and 1024 dp in English, 360 dp in the others,
     *  and a grey one at 360 dp in English (a state must read without colour). A piece is cut to its own height. */
    fun pictures() {
        val task = System.getenv("REVIEW").orEmpty().ifEmpty { return }
        val dir = File("../../review/$task/android").apply { mkdirs() }
        val name = "${entry.path.replace('/', '-')}-${lang.code}"
        for (width in if (lang == Lang.EN) listOf(360, 1024) else listOf(360)) {
            save(picture(width), File(dir, "$name-$width.png"))
        }
        if (lang == Lang.EN) save(grey(picture(360)), File(dir, "$name-360-grey.png"))
    }

    fun picture(width: Int): Bitmap {
        at(width, height = if (entry.kind == Kind.SCREEN) HEIGHT else 2000)
        val image = rule.onNodeWithTag("entry", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        if (entry.kind == Kind.SCREEN) return image
        val root = entryNode()
        // The lowest leaf (an icon, a line of words): the boxes around them fill the window.
        val bottom = nodes().filter { it.children.isEmpty() }.maxOfOrNull { it.positionInRoot.y + it.size.height }?.minus(root.positionInRoot.y)
            ?.plus(16 * root.layoutInfo.density.density)?.toInt() ?: image.height
        return Bitmap.createBitmap(image, 0, 0, image.width, bottom.coerceIn(1, image.height))
    }

    fun grey(image: Bitmap): Bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawBitmap(image, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) })
    }

    fun save(image: Bitmap, file: File) = file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
fun SemanticsNode.tag(): String? = config.getOrNull(SemanticsProperties.TestTag)
fun SemanticsNode.words(): String = all().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }.joinToString(" ")
fun SemanticsNode.name(): String = tag() ?: words().take(40).ifEmpty { config.getOrNull(SemanticsProperties.Role)?.toString() ?: "a box" }
private fun SemanticsNode.layout(): TextLayoutResult? {
    val get = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return null
    return mutableListOf<TextLayoutResult>().takeIf { get(it) }?.firstOrNull()
}

/** Words hidden: a line is wider than the text itself, a line is cut with "…", or the lines are taller than the text.
 *  Not didOverflowWidth: the layout semantics hands over is made at the full width the text could take (so centred
 *  lines sit elsewhere too; only a line's own width is compared). */
private fun TextLayoutResult.cutOff(width: Int) = didOverflowHeight ||
    (0 until lineCount).any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > width + 1 }

/** The lines a failing test prints: one per problem, `<check>: <problem>`, read by tools/verify.py. */
fun report(found: Map<String, List<String>>) = found.flatMap { (check, problems) -> problems.map { "$check: $it" } }.joinToString("\n")
