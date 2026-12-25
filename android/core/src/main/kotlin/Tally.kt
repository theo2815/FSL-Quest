package ph.fslquest.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

// Test mode's counts (S3-30, FR-129), the twin of the website's data/accuracy.ts and accuracytest/tally.ts: a row is a
// sign, the tester's mark and three counts, never a hand point, frame, picture, time or person.

/** The tester's mark: signing the shown sign, or a wrong sign on purpose. */
enum class Intent { CORRECT, WRONG }

enum class Outcome { MATCHED, NOT_MATCHED, CANT_SEE }

data class TryRow(val sign: String, val intent: Intent, val matched: Int, val notMatched: Int, val cantSee: Int) {
    val key get() = "$sign|${word(intent)}"
}

data class Counts(val matched: Int, val notMatched: Int, val cantSee: Int)

/** One sign, the two marks side by side. */
data class TallyLine(val sign: String, val correct: Counts, val wrong: Counts)

// The content's sign ID shape (tools/content.py), with a cap so nothing long is stored.
private val SIGN_ID = Regex("^sign-[a-z0-9-]{1,40}$")
private val ORDER = compareBy<TryRow>({ it.sign }, { it.intent })
private val PRETTY = Json { prettyPrint = true }

private fun word(intent: Intent) = intent.name.lowercase()

private fun more(n: Int) = if (n == Int.MAX_VALUE) n else n + 1

fun addTry(rows: List<TryRow>, sign: String, intent: Intent, outcome: Outcome): List<TryRow> {
    require(SIGN_ID.matches(sign)) { "not a sign id" }
    val old = rows.find { it.sign == sign && it.intent == intent } ?: TryRow(sign, intent, 0, 0, 0)
    val new = when (outcome) {
        Outcome.MATCHED -> old.copy(matched = more(old.matched))
        Outcome.NOT_MATCHED -> old.copy(notMatched = more(old.notMatched))
        Outcome.CANT_SEE -> old.copy(cantSee = more(old.cantSee))
    }
    return rows - old + new
}

fun tallyLines(rows: List<TryRow>): List<TallyLine> = rows.groupBy { it.sign }.toSortedMap().map { (sign, own) ->
    fun counts(intent: Intent) = own.filter { it.intent == intent }
        .let { r -> Counts(r.sumOf { it.matched }, r.sumOf { it.notMatched }, r.sumOf { it.cantSee }) }
    TallyLine(sign, correct = counts(Intent.CORRECT), wrong = counts(Intent.WRONG))
}

/** The counts as a file. [build] is the caller's mark of the study build, so this module never holds it. */
fun exportText(rows: List<TryRow>, build: String): String = PRETTY.encodeToString(
    JsonElement.serializer(),
    buildJsonObject {
        put("version", 1)
        put("build", build)
        putJsonArray("rows") {
            for (r in rows.sortedWith(ORDER)) add(
                buildJsonObject {
                    put("key", r.key)
                    put("sign", r.sign)
                    put("intent", word(r.intent))
                    put("matched", r.matched)
                    put("notMatched", r.notMatched)
                    put("cantSee", r.cantSee)
                },
            )
        }
    },
)

/** The rows of a file of [exportText]. A file can be edited by hand: only the six fields are read, and a bad row is dropped.
 *  Throws IllegalArgumentException on text that is not this file. */
fun parseRows(text: String): List<TryRow> {
    val file = Json.parseToJsonElement(text) as? JsonObject
    val rows = file?.get("rows") as? JsonArray
    require(rows != null && file["version"] == JsonPrimitive(1)) { "not a counts file" }
    return rows.mapNotNull { (it as? JsonObject)?.let(::clean) }.distinctBy { it.key }
}

private fun clean(r: JsonObject): TryRow? {
    fun string(name: String) = (r[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
    fun count(name: String) = (r[name] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()?.takeIf { it >= 0 } ?: 0
    val sign = string("sign")?.takeIf(SIGN_ID::matches) ?: return null
    val intent = Intent.entries.find { word(it) == string("intent") } ?: return null
    return TryRow(sign, intent, count("matched"), count("notMatched"), count("cantSee")).takeIf { it.key == string("key") }
}
