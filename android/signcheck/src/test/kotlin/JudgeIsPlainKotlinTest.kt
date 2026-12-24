package ph.fslquest.signcheck

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** The judge is plain maths: nothing of Android in it, so the same file runs on any JVM. */
class JudgeIsPlainKotlinTest {
    @Test
    fun theJudgeAndItsFeaturesNameNoAndroidPackage() {
        val android = Regex("""\bandroidx?\.""")
        for (name in listOf("Judge.kt", "Features.kt")) {
            val lines = File("src/main/kotlin", name).readLines()
            assertEquals(name, emptyList<String>(), lines.filter { android.containsMatchIn(it) })
        }
    }
}
