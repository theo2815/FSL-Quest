package ph.fslquest.signcheck

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ph.fslquest.core.SignId

class ScriptedCheckerTest {
    private val a = SignId("sign-a")
    private val b = SignId("sign-b")

    @Test
    fun `scripted answers come back in order, then the script is used up`() = runTest {
        val c = ScriptedChecker(listOf(CheckAnswer.Matched, CheckAnswer.NotMatched(MissHint.SIGN_SLOWER)))
        assertEquals(CheckAnswer.Matched, c.tryOnce(a, 1000))
        assertEquals(CheckAnswer.NotMatched(MissHint.SIGN_SLOWER), c.tryOnce(a, 1000))
        try {
            c.tryOnce(a, 1000)
            fail("the third try should throw")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!, e.message!!.startsWith("FSLQ-STANDIN"))
        }
    }

    @Test
    fun `scripted start moves LOADING to READY and counts starts, stop counts stops and goes back to LOADING`() = runTest {
        val c = ScriptedChecker(emptyList())
        val seen = mutableListOf<CheckState>()
        val off = c.onState { seen += it }
        assertEquals(CheckState.LOADING, c.state)
        c.start()
        assertEquals(CheckState.READY, c.state)
        assertEquals(1, c.starts)
        c.stop()
        assertEquals(CheckState.LOADING, c.state)
        assertEquals(1, c.stops)
        assertEquals(listOf(CheckState.READY, CheckState.LOADING), seen)
        off()
        c.start()
        assertEquals(2, c.starts)
        assertEquals(listOf(CheckState.READY, CheckState.LOADING), seen)
    }

    @Test
    fun `scripted handsSeen(true) moves READY to HANDS_SEEN and handsSeen(false) moves it back, while LOADING it does nothing`() = runTest {
        val c = ScriptedChecker(emptyList())
        c.handsSeen(true)
        assertEquals(CheckState.LOADING, c.state)
        c.start()
        c.handsSeen(true)
        assertEquals(CheckState.HANDS_SEEN, c.state)
        c.handsSeen(false)
        assertEquals(CheckState.READY, c.state)
    }

    @Test
    fun `scripted failStart makes start throw a CheckerError of that failure and the state stays LOADING`() = runTest {
        val wrong = mutableListOf<String>()
        for (f in CheckerFailure.entries) {
            val c = ScriptedChecker(emptyList(), failStart = f)
            val got = runCatching { c.start() }.exceptionOrNull()
            if ((got as? CheckerError)?.failure != f || c.state != CheckState.LOADING) wrong += "$f: $got, ${c.state}"
        }
        assertEquals(7, CheckerFailure.entries.size)
        assertTrue(wrong.joinToString("; "), wrong.isEmpty())
    }

    @Test
    fun `scripted asked lists the signs tryOnce was asked, in order`() = runTest {
        val c = ScriptedChecker(listOf(CheckAnswer.Matched, CheckAnswer.CannotSee(CannotSeeReason.TOO_DARK)))
        c.tryOnce(b, 1000)
        c.tryOnce(a, 1000)
        assertEquals(listOf(b, a), c.asked)
    }

    @Test
    fun `scripted beforeReady holds the state LOADING until it returns`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val c = ScriptedChecker(emptyList(), beforeReady = { gate.await() })
        launch { c.start() }
        runCurrent()
        assertEquals(CheckState.LOADING, c.state)
        gate.complete(Unit)
        runCurrent()
        assertEquals(CheckState.READY, c.state)
    }

    @Test
    fun `scripted stop while start waits makes that start throw STOPPED and the state stays LOADING`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val c = ScriptedChecker(emptyList(), beforeReady = { gate.await() })
        val r = async { runCatching { c.start() } }
        runCurrent()
        c.stop()
        gate.complete(Unit)
        val got = r.await().exceptionOrNull()
        assertEquals(CheckerFailure.STOPPED, (got as? CheckerError)?.failure)
        assertEquals(CheckState.LOADING, c.state)
    }
}
