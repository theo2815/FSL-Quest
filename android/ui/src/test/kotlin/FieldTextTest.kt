package ph.fslquest.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a Field keeps of what the user typed or pasted (the website's Field: a name never holds a line break, AF-10). */
class FieldTextTest {
    @Test
    fun `a one-line field turns a line break into a space`() {
        assertEquals("Greetings for Grade 9", fieldText(FieldKind.NAME, "Greetings\nfor Grade 9", 60))
        assertEquals("a b", fieldText(FieldKind.TEXT, "a\r\nb", null))
        assertEquals("a b", fieldText(FieldKind.SEARCH, "a\rb", null))
    }

    @Test
    fun `long text keeps its lines`() {
        assertEquals("one\ntwo", fieldText(FieldKind.LONG, "one\ntwo", 500))
    }

    @Test
    fun `the class code is 6 capital letters or digits`() {
        assertEquals("K7P2QX", fieldText(FieldKind.CODE, "k7p2qx9", null))
    }

    @Test
    fun `a number keeps its digits`() {
        assertEquals("20", fieldText(FieldKind.NUMBER, "2a0", null))
    }

    @Test
    fun `nothing past the most letters`() {
        assertEquals("abcde", fieldText(FieldKind.TEXT, "abcdefg", 5))
    }

    @Test
    fun `a date value and the picker's millis are the same day in UTC`() {
        assertEquals(86_400_000L, dateMillis("1970-01-02"))
        assertEquals("2026-12-05", dateValue(dateMillis("2026-12-05")!!))
        assertNull(dateMillis(""))
    }
}
