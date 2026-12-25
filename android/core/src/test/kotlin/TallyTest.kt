package ph.fslquest.core

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// Test mode's counts (S3-30, FR-129), the twin of web/src/lib/data/accuracy.test.ts and tally.test.ts.
class TallyTest {
    private val none = emptyList<TryRow>()
    private val zero = Counts(0, 0, 0)

    private fun rowsOf(text: String) = Json.parseToJsonElement(text).jsonObject.getValue("rows").jsonArray.map { it.jsonObject }

    private fun file(vararg rows: String) = """{"version":1,"build":"b","rows":[${rows.joinToString(",")}]}"""

    @Test
    fun `addTry counts a matched correct try for a sign`() {
        val once = addTry(none, "sign-a", Intent.CORRECT, Outcome.MATCHED)
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 1, 0, 0)), once)
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 2, 0, 0)), addTry(once, "sign-a", Intent.CORRECT, Outcome.MATCHED))
    }

    @Test
    fun `a wrong-on-purpose mark keeps its own row`() {
        val rows = addTry(addTry(none, "sign-a", Intent.CORRECT, Outcome.MATCHED), "sign-a", Intent.WRONG, Outcome.NOT_MATCHED)
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 1, 0, 0), TryRow("sign-a", Intent.WRONG, 0, 1, 0)), rows)
    }

    @Test
    fun `a cant-see try adds to cantSee only`() {
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 0, 0, 1)), addTry(none, "sign-a", Intent.CORRECT, Outcome.CANT_SEE))
    }

    @Test
    fun `a row holds exactly key, sign, intent, matched, notMatched and cantSee`() {
        val row = rowsOf(exportText(addTry(none, "sign-a", Intent.WRONG, Outcome.MATCHED), "b")).single()
        assertEquals(listOf("key", "sign", "intent", "matched", "notMatched", "cantSee"), row.keys.toList())
        assertEquals("sign-a|wrong", row.getValue("key").jsonPrimitive.content)
        assertEquals("wrong", row.getValue("intent").jsonPrimitive.content)
    }

    @Test
    fun `exportText gives counts per sign and nothing else`() {
        val text = exportText(addTry(none, "sign-a", Intent.CORRECT, Outcome.NOT_MATCHED), "the caller's mark")
        val file = Json.parseToJsonElement(text).jsonObject
        assertEquals(setOf("version", "build", "rows"), file.keys)
        assertEquals(JsonPrimitive(1), file["version"])
        assertEquals("the caller's mark", file.getValue("build").jsonPrimitive.content)
        for (row: JsonObject in rowsOf(text)) assertTrue(row.values.all { it is JsonPrimitive })
        for (word in listOf("points", "frames", "light")) assertFalse(word, word in text)
        assertFalse("a date", Regex("""\d{4}-\d{2}-\d{2}""").containsMatchIn(text))
    }

    @Test
    fun `lines are sorted by sign with correct before wrong`() {
        val rows = listOf(
            TryRow("sign-b", Intent.WRONG, 0, 4, 0), TryRow("sign-b", Intent.CORRECT, 3, 0, 0),
            TryRow("sign-a", Intent.WRONG, 0, 2, 0), TryRow("sign-a", Intent.CORRECT, 1, 0, 0),
        )
        assertEquals(
            listOf(
                TallyLine("sign-a", correct = Counts(1, 0, 0), wrong = Counts(0, 2, 0)),
                TallyLine("sign-b", correct = Counts(3, 0, 0), wrong = Counts(0, 4, 0)),
            ),
            tallyLines(rows),
        )
        assertEquals(
            listOf("sign-a|correct", "sign-a|wrong", "sign-b|correct", "sign-b|wrong"),
            rowsOf(exportText(rows, "b")).map { it.getValue("key").jsonPrimitive.content },
        )
    }

    @Test
    fun `a sign with only wrong tries still gets a line with zero correct counts`() {
        assertEquals(listOf(TallyLine("sign-a", zero, Counts(0, 1, 0))), tallyLines(addTry(none, "sign-a", Intent.WRONG, Outcome.NOT_MATCHED)))
    }

    @Test
    fun `parseRows reads back what exportText wrote`() {
        val rows = listOf(TryRow("sign-a", Intent.CORRECT, 1, 2, 3), TryRow("sign-a", Intent.WRONG, 4, 5, 6))
        assertEquals(rows, parseRows(exportText(rows, "b")))
        assertEquals(none, parseRows(exportText(none, "b")))
        for (bad in listOf("", "not json", "[]", "{}", """{"version":1,"rows":{}}""", """{"version":2,"rows":[]}""")) {
            assertThrows(bad, IllegalArgumentException::class.java) { parseRows(bad) }
        }
    }

    @Test
    fun `Tally kt names no android, file or clock thing`() {
        val src = File("src/main/kotlin/Tally.kt").readText()
        for (word in listOf("android", "java.io", "java.nio", "System.", "FSLQ-STUDY-ONLY")) assertFalse(word, word in src)
    }

    @Test
    fun `addTry refuses a sign that is not a sign id`() {
        for (bad in listOf("A b", "sign-" + "a".repeat(41))) {
            assertThrows(bad, IllegalArgumentException::class.java) { addTry(none, bad, Intent.CORRECT, Outcome.MATCHED) }
        }
    }

    @Test
    fun `parseRows drops a row whose key is not its sign and mark`() {
        assertEquals(none, parseRows(file("""{"key":"sign-b|correct","sign":"sign-a","intent":"correct","matched":1,"notMatched":0,"cantSee":0}""")))
    }

    @Test
    fun `parseRows drops a row whose sign is not a sign id or whose mark is unknown`() {
        val rows = parseRows(
            file(
                """{"key":"A b|correct","sign":"A b","intent":"correct","matched":1,"notMatched":0,"cantSee":0}""",
                """{"key":"sign-a|maybe","sign":"sign-a","intent":"maybe","matched":1,"notMatched":0,"cantSee":0}""",
                """"not a row"""", """{"key":[],"sign":{},"intent":null}""",
                """{"key":"sign-a|wrong","sign":"sign-a","intent":"wrong","matched":1,"notMatched":0,"cantSee":0,"note":"left out"}""",
            ),
        )
        assertEquals(listOf(TryRow("sign-a", Intent.WRONG, 1, 0, 0)), rows)
    }

    @Test
    fun `parseRows turns a count that is negative or not a whole number into 0`() {
        fun row(matched: String, notMatched: String) =
            """{"key":"sign-a|correct","sign":"sign-a","intent":"correct","matched":$matched,"notMatched":$notMatched,"cantSee":7}"""
        val kept = listOf(TryRow("sign-a", Intent.CORRECT, 0, 0, 7))
        assertEquals(kept, parseRows(file(row("-1", "1.5"))))
        assertEquals(kept, parseRows(file(row("\"3\"", "null"))))
        assertEquals(kept, parseRows(file(row("[1]", "2147483648"))))
    }

    @Test
    fun `a full count stays full and never turns negative`() {
        val full = listOf(TryRow("sign-a", Intent.CORRECT, Int.MAX_VALUE, 0, 0))
        assertEquals(full, addTry(full, "sign-a", Intent.CORRECT, Outcome.MATCHED))
    }

    @Test
    fun `parseRows keeps the first of two rows with one key`() {
        fun row(matched: Int) = """{"key":"sign-a|correct","sign":"sign-a","intent":"correct","matched":$matched,"notMatched":0,"cantSee":0}"""
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 1, 0, 0)), parseRows(file(row(1), row(2))))
    }
}
