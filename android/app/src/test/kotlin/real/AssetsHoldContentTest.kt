package ph.fslquest.app.real

import android.content.res.AssetManager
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
import ph.fslquest.core.LessonId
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
