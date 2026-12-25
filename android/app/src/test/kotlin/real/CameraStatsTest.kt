package ph.fslquest.app.real

import android.Manifest
import android.app.Application
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import ph.fslquest.app.phoneChecker
import ph.fslquest.core.BuildKind
import ph.fslquest.signcheck.CheckerError

/**
 * The line of speed numbers a camera step ends with (fslq-stats): dev and study print it, a normal build never does. The
 * checker is the one the app makes; this laptop cannot run the hand tracker, so each step ends at once with no frame.
 */
@RunWith(RobolectricTestRunner::class)
class CameraStatsTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    private fun linesOf(kind: BuildKind): List<String> {
        ShadowLog.clear()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        assertThrows(CheckerError::class.java) { runBlocking { phoneChecker(app, kind).start() } }
        // "stopped in" is the last thing a step logs, on the checker's own thread: after it, the step has said everything.
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (ShadowLog.getLogsForTag("SignCheck").none { it.msg.startsWith("stopped in") }) {
            assertTrue("the step never ended", System.nanoTime() < end)
            Thread.sleep(10)
        }
        return ShadowLog.getLogs().filter { "FSLQ-STATS" in it.tag || "fps" in it.msg }.map { "${it.tag} ${it.msg}" }
    }

    @Test
    fun `a dev and a study build print one line of numbers when the camera step ends`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY) // a decimal comma never gets into the line
            for (kind in listOf(BuildKind.DEV, BuildKind.STUDY)) assertEquals(kind.name, listOf("FSLQ-STATS ready_ms=-1 fps=0.0"), linesOf(kind))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `a normal build prints nothing`() = assertEquals(emptyList<String>(), linesOf(BuildKind.NORMAL))
}
