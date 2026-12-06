package ph.fslquest.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** F-034, F-041: a stored date-time (UTC) in words, in Manila time, which has no daylight time; the website's
 *  dateTimeWords tests in web/src/lib/data/text.test.ts. */
class DateWordsTest {
    private val text = Text.load(File("../../shared/text").listFiles { f -> f.extension == "json" }!!.map { it.readText() })

    @Test
    fun `15_59 UTC on Dec 10 2026 is "Thu, Dec 10, 11_59 PM" in Manila`() {
        assertEquals("Thu, Dec 10, 11:59\u00a0PM", text.dateTimeWords("2026-12-10T15:59:00.000Z"))
    }

    @Test
    fun `16_00 UTC is "Fri, Dec 11, 12_00 AM", the next day`() {
        assertEquals("Fri, Dec 11, 12:00\u00a0AM", text.dateTimeWords("2026-12-10T16:00:00Z"))
    }

    @Test
    fun `the month and weekday words follow the text language`() {
        assertEquals("Huw, Dis 10, 9:30\u00a0AM", text.inLang(Lang.FIL).dateTimeWords("2026-12-10T01:30:00Z"))
    }

    @Test
    fun `AM and PM stay on one line`() {
        val shown = text.dateTimeWords("2026-12-10T04:05:00Z")
        assertFalse(shown, Regex("""\d (AM|PM)""").containsMatchIn(shown))
        assertTrue(shown, shown.endsWith("12:05\u00a0PM"))
    }

    @Test
    fun `a value that is not a date-time gives an empty string`() {
        for (bad in listOf("", "2026-12-10", "yesterday", "2026-02-30T10:00:00Z", "2026-12-10T25:00:00Z", "2026-12-10T24:00:00Z")) {
            assertEquals(bad, "", text.dateTimeWords(bad))
        }
    }

    @Test
    fun `the date part is "Thu, Dec 10" for "2026-12-09T20_00_00Z"`() {
        // 04:00 in Manila: the day turns at Manila's midnight, not at UTC's.
        assertEquals("Thu, Dec 10, 4:00\u00a0AM", text.dateTimeWords("2026-12-09T20:00:00Z"))
    }
}
