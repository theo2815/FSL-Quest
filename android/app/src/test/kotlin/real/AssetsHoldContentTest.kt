package ph.fslquest.app.real

import android.content.res.AssetManager
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.BuildKind
import ph.fslquest.core.CameraState
import ph.fslquest.core.LessonId
import ph.fslquest.core.Rng
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.data.ContentLoader
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.findLesson

/** What the build packs into the app's assets: the content and the numbers, never a rule example or a recording (F-026, SR-17). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class AssetsHoldContentTest {
    private val assets: AssetManager = RuntimeEnvironment.getApplication().assets

    /** Every asset file under [dir], as its path. */
    private fun walk(dir: String): List<String> = assets.list(dir).orEmpty().flatMap { name ->
        val path = if (dir.isEmpty()) name else "$dir/$name"
        if (assets.list(path).isNullOrEmpty()) listOf(path) else walk(path)
    }

    @Test
    fun `NFR-48 theBuildCopiesContentAndNumbers`() {
        assertNotNull(findLesson(ContentLoader.fromAssets(assets, BuildKind.DEV), LessonId("lesson-alphabet-1")))
        assertEquals(60, RulesLoader.numbersFromAssets(assets).quizGate)
    }

    @Test
    fun `FR-47 a dev build's assets hold the Android camera list, every entry draft, and a normal build checks none of them`() {
        val content = ContentLoader.fromAssets(assets, BuildKind.DEV)
        // android/camera-list.json; a unit test runs in android/app/.
        val listed = Regex("\"sign\": *\"([^\"]+)\"").findAll(File("../camera-list.json").readText()).map { it.groupValues[1] }.toList()
        assertEquals(('a'..'z').map { "sign-$it" }, listed) // all 26 letters (SC-ALPHABET-2)
        assertEquals(listed, content.camera.map { it.sign.v })
        assertEquals(setOf(CameraState.DRAFT), content.camera.map { it.state }.toSet())
        assertTrue(cameraSigns(content, BuildKind.NORMAL).isEmpty())
    }

    /** A Challenge and a Final Quest pick a few letters each run, so many runs are looked at. */
    @Test
    fun `FR-47 every way to play asks for all 26 letters with the camera in a dev and a study build`() {
        val content = ContentLoader.fromAssets(assets, BuildKind.DEV)
        val numbers = RulesLoader.numbersFromAssets(assets)
        val all = ('a'..'z').map { SignId("sign-$it") }
        for (kind in listOf(BuildKind.DEV, BuildKind.STUDY)) {
            val camera = cameraSigns(content, kind)
            val random = Random(1)
            val rng = object : Rng { override fun int(maxExclusive: Int) = random.nextInt(maxExclusive) }
            fun asked(activity: Activity, ids: List<String>, signs: List<SignId>? = null, later: Boolean = false) = ids
                .flatMap { buildPlan(activity, it, content, numbers, camera, rng, signs, later).steps }
                .filterIsInstance<Step.Camera>().flatMap { it.signs }.distinct().sortedBy { it.v }
            val lessons = (1..6).map { "lesson-alphabet-$it" }
            assertEquals("$kind lessons", all, asked(Activity.LESSON, lessons))
            assertEquals("$kind Sign Check later", all, asked(Activity.LESSON, lessons, later = true))
            assertEquals("$kind Challenges", all, asked(Activity.CHALLENGE, List(200) { "challenge-alphabet-${it % 2 + 1}" }))
            assertEquals("$kind Final Quest", all, asked(Activity.FINAL, List(200) { "final-alphabet" }))
            assertEquals("$kind Practice", all, asked(Activity.PRACTICE, listOf("shuffle"), signs = all))
        }
    }

    @Test
    fun ruleExamplesAreNotPacked() {
        val ours = listOf("content", "rules", "media", "models", "text", "fonts").flatMap { walk(it) }
        val packed = ours.filter { val name = it.substringAfterLast('/'); name == "index.json" || name.endsWith("-examples.json") || it.startsWith("content/schemas/") }
        assertTrue(packed.toString(), packed.isEmpty())
        assertEquals(listOf("numbers.json"), assets.list("rules").orEmpty().toList())
        val content = walk("content").filterNot { Regex("""content/(signs|lessons|topics|cards)/[^/]+\.json|content/camera-list\.json""").matches(it) }
        assertTrue("content outside what the loader reads: $content", content.isEmpty())
    }

    @Test
    fun thereIsNoRecordingInTheAssets() {
        val recordings = walk("").map { it.lowercase() }.filter { "/recordings/" in "/$it" || it.endsWith(".hc") }
        assertTrue(recordings.toString(), recordings.isEmpty())
    }
}
