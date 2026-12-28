package ph.fslquest.signcheck

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which checker files the app may trust: the twin of the RG-5 and RG-5b cases of webchecker.test.ts (SR-12). */
class CheckerFileCheckTest {
    private val hold = SignEntry("hold", passLine = 1.0, gap = 1.0, holdMs = 300.0, lookAlikes = listOf("sign-b"), examples = listOf(zeros(63)))
    private val path = List(16) { zeros(2) }
    private val move = hold.copy(kind = "move", holdMs = 0.0, minMove = 0.5, pathExamples = listOf(path))

    private fun zeros(k: Int) = List(k) { 0.0 }
    private fun ones(k: Int) = List(k) { 1.0 }
    private fun fileOf(a: SignEntry, version: Int = 1, b: SignEntry = hold.copy(lookAlikes = emptyList())) =
        CheckerFile(version, mapOf("sign-a" to a, "sign-b" to b))

    @Test
    fun `wellFormed accepts the committed checker`() {
        assertTrue(wellFormed(Judge.checkerFrom(File("../../shared/models/checker.json").readText())))
    }

    @Test
    fun `wellFormed refuses a number that is not finite or a list of the wrong size`() {
        assertTrue("a good hold sign", wellFormed(fileOf(hold)))
        assertTrue("a good move sign", wellFormed(fileOf(move)))
        val nan = Double.NaN
        val infinite = Double.POSITIVE_INFINITY
        val refused = mapOf(
            "an infinite passLine" to hold.copy(passLine = infinite),
            "a passLine of 0" to hold.copy(passLine = 0.0),
            "a gap that is not a number" to hold.copy(gap = nan),
            "an infinite gap" to hold.copy(gap = infinite),
            "a gap of 0" to hold.copy(gap = 0.0),
            "a holdMs under 0" to hold.copy(holdMs = -1.0),
            "an infinite holdMs" to hold.copy(holdMs = infinite),
            "a hold sign with holdMs 0 (one frame would pass)" to hold.copy(holdMs = 0.0),
            "a hold sign with a minMove" to hold.copy(minMove = 0.5),
            "a hold sign with a path" to hold.copy(pathExamples = listOf(path)),
            "an unknown kind" to hold.copy(kind = "wave"),
            "no example" to hold.copy(examples = emptyList()),
            "an example of 62 numbers" to hold.copy(examples = listOf(zeros(63), zeros(62))),
            "an example holding NaN" to hold.copy(examples = listOf(zeros(62) + nan)),
            "a move with a holdMs under 0" to move.copy(holdMs = -1.0),
            "a move with no minMove" to move.copy(minMove = null),
            "a move with a minMove of 0" to move.copy(minMove = 0.0),
            "a move with an infinite minMove" to move.copy(minMove = infinite),
            "a move with no path" to move.copy(pathExamples = null),
            "a move with an empty path list" to move.copy(pathExamples = emptyList()),
            "a move with a 15-point path" to move.copy(pathExamples = listOf(path, path.drop(1))),
            "a path point of 3 numbers" to move.copy(pathExamples = listOf(path.drop(1) + listOf(zeros(3)))),
            "a path point holding NaN" to move.copy(pathExamples = listOf(path.drop(1) + listOf(listOf(0.0, nan)))),
        )
        for ((what, entry) in refused) assertFalse(what, wellFormed(fileOf(entry)))
        for (version in listOf(0, 3, 99)) assertFalse("version $version", wellFormed(fileOf(hold, version)))
        assertFalse("a bad entry beside a good one", wellFormed(fileOf(hold, b = move.copy(minMove = null))))
    }

    @Test
    fun `wellFormed refuses a look-alike that has no entry`() {
        for (e in listOf(hold, move)) assertFalse(e.kind, wellFormed(fileOf(e.copy(lookAlikes = listOf("sign-b", "sign-zz")))))
    }

    @Test
    fun `wellFormed needs spread and depthWeight on every version 2 entry and on no version 1 entry`() {
        val good = hold.copy(spread = ones(63), depthWeight = 0.0)
        val other = good.copy(lookAlikes = emptyList())
        for (e in listOf(good, good.copy(depthWeight = 1.0), good.copy(spread = List(63) { 1e-6 }))) assertTrue(wellFormed(fileOf(e, 2, other)))
        val refused = mapOf(
            "no spread" to good.copy(spread = null),
            "no depthWeight" to good.copy(depthWeight = null),
            "a spread of 62 numbers" to good.copy(spread = ones(62)),
            "a spread of 0" to good.copy(spread = ones(62) + 0.0),
            "an infinite spread" to good.copy(spread = ones(62) + Double.POSITIVE_INFINITY),
            "a spread under 1e-6 (its weight would overflow)" to good.copy(spread = ones(62) + 1e-320),
            "a depthWeight over 1" to good.copy(depthWeight = 2.0),
            "a depthWeight under 0" to good.copy(depthWeight = -1.0),
            "a depthWeight NaN" to good.copy(depthWeight = Double.NaN),
        )
        for ((what, entry) in refused) assertFalse(what, wellFormed(fileOf(entry, 2, other)))
        assertFalse("version 1 with a spread", wellFormed(fileOf(hold.copy(spread = ones(63)))))
        assertFalse("version 1 with a depthWeight", wellFormed(fileOf(hold.copy(depthWeight = 1.0))))
    }

    // A made-up version 3 file: 2 letters, 2 hidden units.
    private val net = Json.parseToJsonElement(File("../../shared/rules/signcheck/v3/min-good-synthetic.json").readText()).jsonObject.getValue("checker").jsonObject

    /** As AndroidChecker.load: a file that does not read, or that wellFormed refuses, never reaches the judge. */
    private fun trusted(file: JsonObject) = try {
        wellFormed(Judge.checkerFrom(file.toString()))
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun raw(v: String) = Json.parseToJsonElement(v)

    /** The file with the value at [path] ("hold.minGood", "mean.0") changed; null takes the field or the item out. */
    private fun JsonElement.with(path: String, change: (JsonElement?) -> JsonElement?): JsonElement {
        val key = path.substringBefore('.')
        val rest = path.substringAfter('.', "")
        fun next(old: JsonElement?) = if (rest.isEmpty()) change(old) else old!!.with(rest, change)
        if (this is JsonArray) return JsonArray(mapIndexedNotNull { i, v -> if (i == key.toInt()) next(v) else v })
        val new = next(jsonObject[key])
        return JsonObject(if (new == null) jsonObject - key else jsonObject + (key to new))
    }

    private fun put(path: String, value: String) = net.with(path) { raw(value) }.jsonObject
    private fun without(path: String) = net.with(path) { null }.jsonObject
    private fun oneMore(path: String) = net.with(path) { JsonArray(it!!.jsonArray + it.jsonArray.last()) }.jsonObject

    @Test
    fun `a good version 3 file is trusted, with one entry a letter`() {
        val file = Judge.checkerFrom(net.toString())
        assertTrue(wellFormed(file))
        assertEquals(setOf("sign-y", "sign-a"), file.signs.keys)
        val edges = listOf("passLine" to "0.5", "passLine" to "1", "hold.goodShare" to "1", "hold.minGood" to "1", "hold.leadMs" to "10000", "spread.3" to "0.000001", "mean.3" to "-7")
        for ((path, value) in edges) assertTrue("$path $value", trusted(put(path, value)))
    }

    @Test
    fun `a broken version 3 file is refused`() {
        val fields = net.keys + listOf("hidden", "output").flatMap { listOf("$it.weights", "$it.bias") } +
            net.getValue("hold").jsonObject.keys.map { "hold.$it" }
        assertEquals(17, fields.size)
        for (f in fields) assertFalse("no $f", trusted(without(f)))
        for (at in listOf("", "hidden.", "output.", "hold.")) assertFalse("another field ${at}x", trusted(put("${at}x", "1")))
        assertFalse("signs beside the net", trusted(put("signs", "{}")))

        // A size that does not agree: one number, row or letter fewer or more.
        for (list in listOf("mean", "spread", "hidden.weights.1", "hidden.weights", "hidden.bias", "output.weights.1", "output.weights", "output.bias")) {
            assertFalse("$list one fewer", trusted(without("$list.0")))
            assertFalse("$list one more", trusted(oneMore(list)))
        }
        assertFalse("a letter with no output", trusted(put("letters", """["sign-y", "sign-a", "sign-b"]""")))
        assertFalse("a letter twice", trusted(put("letters", """["sign-y", "sign-y"]""")))
        val noUnit = put("hidden", """{"weights": [], "bias": []}""").with("output.weights") { raw("[[], []]") }.jsonObject
        assertFalse("no hidden unit", trusted(noUnit))
        val oneLetter = put("letters", """["sign-y"]""").with("output.weights.1") { null }.with("output.bias.1") { null }.jsonObject
        assertFalse("one letter, with no rival", trusted(oneLetter))

        val numbers = listOf("mean.0", "spread.80", "hidden.weights.0.5", "hidden.bias.1", "output.weights.1.0", "output.bias.0", "passLine") +
            net.getValue("hold").jsonObject.keys.map { "hold.$it" }
        for (at in numbers) for (v in listOf("1e999", "null", "\"NaN\"")) assertFalse("$at $v", trusted(put(at, v)))
        val refused = listOf(
            "passLine" to "0.49", "passLine" to "1.01", "spread.0" to "0", "spread.0" to "-1", "spread.0" to "9e-7",
            "hold.holdMs" to "0", "hold.holdMs" to "-1000", "hold.forgiveMs" to "0", "hold.forgiveMs" to "-250",
            "hold.minGood" to "0", "hold.minGood" to "2.5", "hold.goodShare" to "0", "hold.goodShare" to "1.01",
            "hold.leadMs" to "0", "hold.leadMs" to "10001", "version" to "4",
        )
        for ((path, value) in refused) assertFalse("$path $value", trusted(put(path, value)))
    }

    /** SC-ALPHABET-1: the same net with the signs that move. */
    @Test
    fun `a file with moving signs is trusted, and a broken moves part is refused`() {
        val moving = Json.parseToJsonElement(File("../../shared/rules/signcheck/v3/move-synthetic.json").readText()).jsonObject.getValue("checker").jsonObject
        assertTrue(trusted(moving))
        assertEquals(setOf("sign-y", "sign-a", "sign-j", "sign-z"), Judge.checkerFrom(moving.toString()).signs.keys)
        fun put(path: String, value: String) = trusted(moving.with("moves.$path") { raw(value) }.jsonObject)
        fun without(path: String) = trusted(moving.with("moves.$path") { null }.jsonObject)
        assertTrue(put("signs.0.point", "0") && put("handLine", "1"))
        assertFalse("moves is null", trusted(moving.with("moves") { raw("null") }.jsonObject))
        val fields = listOf("maxMs", "gapMs", "restMs", "step", "cost", "minMove", "maxMove", "maxBefore", "handLine", "signs") +
            listOf("sign", "point", "strokes", "passLine", "minShare", "minCos", "minBend", "minPalm", "hand", "hand.weights", "hand.bias").map { "signs.0.$it" }
        for (f in fields) assertFalse("no $f", without(f))
        for (f in listOf("signs.0.strokes.0", "signs.0.strokes.0.0", "signs.0.minShare.0", "signs.0.minBend.0", "signs.0.hand.weights.0")) assertFalse("$f one fewer", without(f))
        for (at in listOf("", "signs.0.", "signs.0.hand.")) assertFalse("another field ${at}x", put("${at}x", "1"))
        val refused = listOf(
            "maxMs" to "0", "maxMs" to "10001", "step" to "0", "cost" to "1.1", "restMs" to "0", "maxMove" to "0", "maxBefore" to "1e999", "gapMs" to "0", "gapMs" to "1e999", "minMove" to "0", "handLine" to "0", "handLine" to "1.01",
            "signs" to "[]", "signs.0.sign" to "\"sign-z\"", "signs.0.sign" to "\"sign-y\"", "signs.0.point" to "21", "signs.0.point" to "-1",
            "signs.0.point" to "0.5", "signs.0.strokes.0.0" to "1e999", "signs.0.strokes.0" to "[2, 0]", "signs.0.minBend.0" to "1.1", "signs.0.minShare.0" to "0", "signs.0.minShare.0" to "1.1", "signs.0.minCos" to "1.1", "signs.0.minPalm" to "1e999",
            "signs.0.passLine" to "0", "signs.0.passLine" to "1e999", "signs.0.hand.bias" to "1e999",
        )
        for ((path, value) in refused) assertFalse("$path $value", put(path, value))
    }

    /** The reader already stops these; a file made another way must not pass either. */
    @Test
    fun `wellFormed itself refuses a version 3 number that is not finite, and a version 3 file with no net`() {
        val good = Judge.checkerFrom(net.toString())
        val moving = Judge.checkerFrom(Json.parseToJsonElement(File("../../shared/rules/signcheck/v3/move-synthetic.json").readText()).jsonObject.getValue("checker").toString())
        val n = good.net!!
        fun file(net: NetChecker) = good.copy(net = net)
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY)) {
            val refused = listOf(
                n.copy(mean = n.mean.drop(1) + bad), n.copy(spread = n.spread.drop(1) + bad), n.copy(passLine = bad),
                n.copy(hidden = n.hidden.copy(bias = listOf(0.0, bad))), n.copy(output = n.output.copy(weights = listOf(listOf(0.0, bad), listOf(0.0, 0.0)))),
                n.copy(hold = n.hold.copy(holdMs = bad)), n.copy(hold = n.hold.copy(forgiveMs = bad)), n.copy(hold = n.hold.copy(goodShare = bad)), n.copy(hold = n.hold.copy(leadMs = bad)),
            )
            for ((i, net) in refused.withIndex()) assertFalse("$i $bad", wellFormed(file(net)))
            val moves = moving.net!!.moves!!
            val first = moves.signs[0]
            val broken = listOf(
                moves.copy(restMs = bad), moves.copy(maxMove = bad), moves.copy(maxBefore = bad),
                moves.copy(signs = listOf(first.copy(minPalm = bad))), moves.copy(signs = listOf(first.copy(minBend = listOf(0.0, bad)))),
                moves.copy(signs = listOf(first.copy(minShare = listOf(0.1, 0.1, bad)))),
            )
            for ((i, m) in broken.withIndex()) assertFalse("moves $i $bad", wellFormed(moving.copy(net = moving.net.copy(moves = m))))
        }
        assertTrue(wellFormed(moving))
        assertTrue(wellFormed(file(n)))
        assertFalse(wellFormed(good.copy(net = null)))
    }
}
