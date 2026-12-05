package ph.fslquest.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The names tools/android_walls.py stops in :core (code-structure § 3), so ./gradlew :core:test stops a slip too.
private val CLOCK = Regex(
    """\b(System\.currentTimeMillis|System\.nanoTime|(Instant|LocalDate|LocalDateTime|LocalTime|ZonedDateTime""" +
        """|OffsetDateTime)\.now|Clock\.System|Math\.random)\b""" +
        """|(?<![\w.])(kotlin\.random|java\.util\.Random|java\.security\.SecureRandom|java\.util\.UUID)\b"""
)
// A // only at a line start or after a space, so "http://x" in a string does not hide the code after it.
private val COMMENT = Regex("""(?m)(^|\s)//.*$|/\*[\s\S]*?\*/""")

class NoClockOrRandomTest {
    @Test
    fun `core sources never read the clock or make a random number`() {
        val files = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())
        val finds = files.flatMap { f ->
            CLOCK.findAll(f.readText().replace(COMMENT, " ")).map { "${f.invariantSeparatorsPath}: ${it.value}" }.toList()
        }
        assertEquals("clock or random in core (both are handed in)", emptyList<String>(), finds)
    }
}
