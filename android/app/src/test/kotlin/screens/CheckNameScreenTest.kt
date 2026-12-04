package ph.fslquest.app.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ph.fslquest.app.features.account.savedName

/** SCR-04's Save rule, the same as the website's: only with a first name; the last name may stay empty (FR-06). */
class CheckNameScreenTest {
    @Test
    fun `an empty or blank first name saves nothing`() {
        assertNull(savedName("", "Reyes"))
        assertNull(savedName("   ", "Reyes"))
    }

    @Test
    fun `a first name saves, trimmed, with or without a last name`() {
        assertEquals("Ana" to "Reyes", savedName("  Ana ", " Reyes "))
        assertEquals("Ana" to "", savedName("Ana", "  "))
    }
}
