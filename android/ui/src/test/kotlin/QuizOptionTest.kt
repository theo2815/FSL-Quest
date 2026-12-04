package ph.fslquest.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a quiz option's words are the answer itself, shown centred and big (the website's QuizOption, audit L569). */
class QuizOptionTest {
    @Test
    fun `one or two characters are the answer itself`() {
        assertTrue(soloAnswer("A"))
        assertTrue(soloAnswer("NG"))
        assertTrue(soloAnswer("7"))
    }

    @Test
    fun `N and a combining tilde count as two characters, as on the website`() {
        assertTrue(soloAnswer("Ñ"))
    }

    @Test
    fun `a word or nothing is not`() {
        assertFalse(soloAnswer("Thank you"))
        assertFalse(soloAnswer("Oo"+"o"))
        assertFalse(soloAnswer(""))
    }
}
