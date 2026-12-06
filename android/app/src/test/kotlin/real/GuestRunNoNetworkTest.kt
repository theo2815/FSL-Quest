package ph.fslquest.app.real

import java.io.File
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.JUnitCore
import org.junit.runner.Request

/**
 * S2's security line on Android (design § 9; NFR-20; S2-35): Lesson 1, played from its start to its quiz result by
 * LessonViewModelTest, opens no socket. A socket factory can be set only once per JVM and never taken back, so the walled
 * run happens in a JVM of its own, started here: the other tests never meet the wall.
 */
// shortcut: the Android proof is the manifest and the walls, no run on a device (and this test sees java.net.Socket only, not NIO or UDP); add a capture when a phone or emulator test exists
class GuestRunNoNetworkTest {
    @Test
    fun `NFR-20 guest run opens no socket`() {
        val sysProps = System.getProperties().stringPropertyNames()
            .filter { it.startsWith("robolectric") || it == "maven.repo.local" }
            .map { "-D$it=${System.getProperty(it)}" }
        // An argument file: the test classpath is longer than a Windows command line may be. Forward slashes, since a
        // backslash is an escape in it.
        val args = File.createTempFile("guest-run", ".args").apply { deleteOnExit() }
        args.writeText((listOf("-Xmx2g") + sysProps + listOf("-cp", System.getProperty("java.class.path"), Walled::class.java.name))
            .joinToString("\n") { "\"${it.replace('\\', '/')}\"" })
        val log = File.createTempFile("guest-run", ".log").apply { deleteOnExit() }
        val child = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path, "@${args.path}")
            .redirectErrorStream(true).redirectOutput(log).start()
        // A child that hangs (a retry loop behind the wall) fails here instead of holding CI until its job limit.
        if (!child.waitFor(10, TimeUnit.MINUTES)) child.destroyForcibly()
        assertEquals(log.readText(), 0, if (child.isAlive) -1 else child.exitValue())
    }

    /** The JVM started above: Lesson 1 once to get Robolectric ready, then the wall, then Lesson 1 again behind it. */
    object Walled {
        private const val PLAY = "FR-55 FR-57 FR-59 passing the quiz saves stars and points once"

        private fun lesson() = JUnitCore().run(Request.method(LessonViewModelTest::class.java, PLAY))
            .apply { failures.forEach { println(it.trace) } }.wasSuccessful()

        @JvmStatic
        fun main(args: Array<String>) {
            check(lesson()) { "Lesson 1 failed before the wall" }
            var opened = 0
            Socket.setSocketImplFactory { opened++; throw SocketException("NFR-20: a guest run opened a socket") }
            check(runCatching { Socket() }.exceptionOrNull() is SocketException) { "the wall does not stop a socket" }
            opened = 0
            val played = lesson()
            println("played=$played sockets=$opened")
            // A socket that the code caught and hid still counts.
            exitProcess(if (played && opened == 0) 0 else 1)
        }
    }
}
