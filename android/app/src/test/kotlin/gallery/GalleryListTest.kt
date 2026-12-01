package ph.fslquest.app.gallery

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The gallery lists every file: each ui gallery entry and each screen sample (Entries.kt keeps the lists by hand). */
class GalleryListTest {
    @Test
    fun `the gallery lists every ui piece`() {
        val files = File("../ui/src/debug/kotlin/gallery").listFiles().orEmpty()
            .filter { it.name.endsWith("Gallery.kt") }.map { it.name.removeSuffix("Gallery.kt") }.sorted()
        assertEquals("ui gallery files not in Entries.kt pieces (or listed without a file)", files, pieces.map { it.title }.sorted())
    }

    @Test
    fun `the gallery lists every screen sample`() {
        val mockup = Regex("""\bmockup\s*=\s*"([^"]+)"""")
        val files = File("src/debug/kotlin/features").walk().filter { it.name.endsWith("Samples.kt") }
            .flatMap { f -> mockup.findAll(f.readText()).map { it.groupValues[1] } }.sorted().toList()
        assertEquals("samples not in Entries.kt sampleFiles (or listed without a file)", files, sampleFiles.flatMap { it.list.map { s -> s.mockup } }.sorted())
        assertEquals("every sample file holds the marker", emptyList<String>(), sampleFiles.map { it.marker }.filter { it != "FSLQ-SAMPLE" })
    }
}
