package ph.fslquest.data

import java.io.File
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.core.BuildKind
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns

/** The loader reads the real shared/content/ and shared/rules/numbers.json, as the build packs them (F-007, F-042). */
class ContentLoaderTest {
    private val shared = File("../../shared")
    private val files = File(shared, "content").walk()
        .filter { it.isFile && it.extension == "json" && !it.path.contains("schemas") }
        .associate { it.relativeTo(File(shared, "content")).invariantSeparatorsPath to it.readText() }
    private val content = ContentLoader.load(files, BuildKind.DEV)

    @Test
    fun loadsAlphabetLessonOneWithItsSigns() {
        val lesson = findLesson(content, LessonId("lesson-alphabet-1"))!!
        assertTrue(lesson.signs.toString(), lesson.signs.size in 3..5)
        for (id in lesson.signs) assertNotNull(id.v, findSign(content, id))
    }

    @Test
    fun everySignHasAMeaningInThreeLanguages() {
        assertTrue(content.signs.isNotEmpty())
        for (s in content.signs.values) for (code in listOf("en", "fil", "ceb")) assertTrue("${s.id.v} $code", s.meaning[code].isNotBlank())
    }

    @Test
    fun anIdNoLongerInContentIsIgnored() {
        assertNull(findSign(content, SignId("sign-gone")))
    }

    @Test
    fun aCameraLessListGivesNoCameraSignInAnyBuildKind() {
        val none = files + ("camera-list.json" to """{"version":1,"signs":[]}""")
        for (kind in BuildKind.entries) assertEquals(kind.name, emptyList<Any>(), ContentLoader.load(none, kind).camera)
    }

    @Test
    fun aListWithOneDraftSignGivesItToDevAndStudyAndHidesItFromNormal() {
        val one = files + ("camera-list.json" to """{"version":1,"signs":[{"sign":"sign-a","state":"draft"}]}""")
        assertEquals(1, ContentLoader.load(one, BuildKind.DEV).camera.size)
        assertEquals(1, ContentLoader.load(one, BuildKind.STUDY).camera.size)
        assertEquals(emptySet<SignId>(), cameraSigns(ContentLoader.load(one, BuildKind.NORMAL), BuildKind.NORMAL))
    }

    @Test
    fun aFileWithAKeyTheTypeLacksFails() {
        val planted = files + ("signs/sign-planted.json" to files.getValue("signs/sign-a.json").replaceFirst("{", """{ "handshape": "x", """))
        assertThrows(SerializationException::class.java) { ContentLoader.load(planted, BuildKind.DEV) }
    }

    @Test
    fun aNewerFileVersionFails() {
        val newer = files + ("signs/sign-a.json" to files.getValue("signs/sign-a.json").replaceFirst(Regex(""""version":\s*1"""), "\"version\": 2"))
        assertThrows(IllegalStateException::class.java) { ContentLoader.load(newer, BuildKind.DEV) }
    }

    @Test
    fun numbersLoadWithTheFilesValues() {
        val n = RulesLoader.numbers(File(shared, "rules/numbers.json").readText())
        assertEquals(listOf(60, 80, 100, 60, 10, 20), listOf(n.stars.one, n.stars.two, n.stars.three, n.quizGate, n.points.quizAnswer, n.points.cameraItem))
    }
}
