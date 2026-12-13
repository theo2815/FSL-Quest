package ph.fslquest.signcheck

import java.lang.reflect.Modifier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import ph.fslquest.core.SignId

class SignCheckerTest {
    @Test
    fun `unavailable start throws CheckerError LOAD, tryOnce throws and never gives Matched, stop twice is safe`() = runTest {
        val c = createUnavailableChecker()
        assertEquals(CheckState.LOADING, c.state)
        assertEquals(CheckerFailure.LOAD, failureOf { c.start() })
        assertEquals(CheckerFailure.LOAD, failureOf { c.tryOnce(SignId("sign-a"), 1000) })
        c.stop()
        c.stop()
        assertEquals(CheckState.LOADING, c.state)
    }

    @Test
    fun `FR-41 an answer never names another sign`() {
        fun fields(k: Class<*>) = k.declaredFields.filter { !Modifier.isStatic(it.modifiers) }.map { it.name }.sorted()
        assertEquals(emptyList<String>(), fields(CheckAnswer.Matched::class.java))
        assertEquals(listOf("hint"), fields(CheckAnswer.NotMatched::class.java))
        assertEquals(listOf("reason"), fields(CheckAnswer.CannotSee::class.java))
        // A property with no stored value (val score get() = 5) has a getter but no field.
        fun getters(k: Class<*>) = k.declaredMethods.filter { !it.isSynthetic && it.parameterCount == 0 && it.name.startsWith("get") }
            .map { it.name }.sorted()
        assertEquals(emptyList<String>(), getters(CheckAnswer.Matched::class.java))
        assertEquals(listOf("getHint"), getters(CheckAnswer.NotMatched::class.java))
        assertEquals(listOf("getReason"), getters(CheckAnswer.CannotSee::class.java))
        // No else: a fourth kind of answer stops the build until this test looks at its fields.
        fun kind(a: CheckAnswer) = when (a) {
            CheckAnswer.Matched -> "matched"
            is CheckAnswer.NotMatched -> "not-matched"
            is CheckAnswer.CannotSee -> "cant-see"
        }
        assertEquals("matched", kind(CheckAnswer.Matched))
    }

    private suspend fun failureOf(block: suspend () -> Any): CheckerFailure? {
        try {
            val got = block()
            fail("expected a CheckerError, got $got")
        } catch (e: CheckerError) {
            return e.failure
        }
        return null
    }
}
