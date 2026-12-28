package ph.fslquest.signcheck

import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.core.Numbers

/** The shared signcheck examples, which the website's and the Python judge pass too (NFR-52, F-445). */
class JudgeExamplesTest {
    @Serializable
    private data class Input(
        val op: String = "judge",
        val sign: String,
        val checker: SignEntry? = null, // op features has none
        val others: Map<String, SignEntry> = emptyMap(),
        val frames: List<HandFrame>,
    )

    @Serializable
    private data class Expect(
        val answer: String? = null,
        val reason: String? = null,
        val hint: String? = null,
        val features: List<Double>? = null,
        val scores: List<Double>? = null,
        val usable: List<Boolean>? = null,
        val good: List<Boolean>? = null,
        val passedAt: Double? = null,
    )

    @Serializable
    private data class Example(val name: String, val why: String? = null, val input: Input, val expect: Expect)

    @Serializable
    private data class Examples(val checker: JsonObject? = null, val examples: List<Example>)

    private val json = Json { ignoreUnknownKeys = true }
    private val n = Json.decodeFromString<Numbers>(File("../../shared/rules/numbers.json").readText()).signCheck
    private val folder = File("../../shared/rules/signcheck")

    private fun casesIn(folder: File) = folder.listFiles().orEmpty()
        .filter { it.name.endsWith(".json") && !it.name.endsWith(".hands.json") }.sortedBy { it.name }

    // A file of v3/ has one checker for all its examples: each gets the entry the app itself would read from it.
    private fun v3Examples(file: File): List<Example> {
        val (checker, examples) = json.decodeFromString<Examples>(file.readText())
        val read = Judge.checkerFrom(checker!!.toString())
        assertTrue(file.name, wellFormed(read))
        return examples.map { it.copy(input = it.input.copy(checker = read.signs.getValue(it.input.sign), others = read.signs)) }
    }

    private val files = casesIn(folder).associate { it.name to json.decodeFromString<Examples>(it.readText()).examples } +
        casesIn(File(folder, "v3")).associate { "v3/${it.name}" to v3Examples(it) }
    private val judged = files.values.flatten().filter { it.input.op == "judge" || it.input.op == "frames" }

    // The word map to the website's answers; no else, so a new word stops the build here.
    private fun words(a: CheckAnswer): String = when (a) {
        CheckAnswer.Matched -> "matched"
        is CheckAnswer.NotMatched -> "not-matched " + when (a.hint) {
            MissHint.MORE_LIGHT -> "light"
            MissHint.MOVE_CLOSER_OR_FARTHER -> "distance"
            MissHint.SIGN_SLOWER -> "slower"
            MissHint.MAKE_THE_MOVE -> "move"
        }
        is CheckAnswer.CannotSee -> "cant-see " + when (a.reason) {
            CannotSeeReason.NO_HAND -> "no-hand"
            CannotSeeReason.PARTLY_OUT -> "partly-out"
            CannotSeeReason.TOO_DARK -> "too-dark"
            CannotSeeReason.TOO_FAR -> "too-far"
        }
    }

    private fun judgeOf(x: Example) = Judge.judge(x.input.checker!!, x.input.frames, n, x.input.others)

    @Test
    fun everyExampleFileGivesItsExpectedAnswers() {
        val problems = mutableListOf<String>()
        val ran = mutableMapOf<String, Int>()
        for ((file, examples) in files) for (x in examples) {
            val (input, expect) = x.input to x.expect
            fun compare(gave: Any?, expected: Any?) {
                if (gave != expected) problems += "$file: ${x.name}: gave $gave, expected $expected"
            }
            fun compareNumbers(got: List<Double>, want: List<Double>, within: Double) {
                if (got.size != want.size) compare("${got.size} numbers", "${want.size} numbers")
                else got.indices.firstOrNull { !(abs(got[it] - want[it]) <= within) }
                    ?.let { compare("${input.op}[$it] = ${got[it]}", want[it]) }
            }
            val net = input.checker?.net
            when (input.op) {
                "features" -> compareNumbers(if (net != null) netFeatures(input.frames.single())!! else normalize(input.frames), expect.features!!, 1e-9)
                "scores" -> compareNumbers(netScores(net!!, netFeatures(input.frames.single())!!), expect.scores!!, 1e-6)
                "frames" -> {
                    val marks = input.frames.map(Judge.frameTest(input.checker!!, n, input.others))
                    val run = marks.fold(HOLD_START) { r, m -> Judge.holdStep(r, m, input.checker) }
                    compare(marks.map { it.usable }, expect.usable!!)
                    compare(marks.map { it.good }, expect.good!!)
                    compare(run.passedAt, expect.passedAt)
                }
                "judge" -> compare(words(judgeOf(x)), listOfNotNull(expect.answer!!, expect.reason, expect.hint).joinToString(" "))
                else -> error("$file: ${x.name}: unknown op ${input.op}")
            }
            ran.merge(if (net != null) "v3 ${input.op}" else input.op, 1, Int::plus)
        }
        println("INFO signcheck examples: $ran")
        assertEquals(emptyList<String>(), problems)
        val named = setOf(
            "frames-synthetic.json", "hold-synthetic.json", "move-synthetic.json", "reasons-synthetic.json",
            "v3/hold-synthetic.json", "v3/min-good-synthetic.json", "v3/move-synthetic.json", "v3/net-synthetic.json",
        )
        assertTrue("${files.keys}", files.keys.containsAll(named) && files.values.all { it.isNotEmpty() })
        // Every case file under the folder ran, whatever folder it sits in: a new one is never skipped in silence.
        val there = folder.walk().filter { it.name.endsWith(".json") && !it.name.endsWith(".hands.json") }
        assertEquals(there.map { it.relativeTo(folder).invariantSeparatorsPath }.toSet(), files.keys)
        assertEquals(files.values.sumOf { it.size }, ran.values.sum())
        assertEquals(setOf("judge", "features", "frames", "v3 judge", "v3 features", "v3 frames", "v3 scores"), ran.keys)
        val v3 = ran.filterKeys { it.startsWith("v3 ") }.values.sum()
        assertTrue("only $v3 version 3 cases ran, there are 102", v3 >= 102)
    }

    /** Leaning a hand back changes no angle and no length between its points, seen from the hand (each over its 3D size). */
    @Test
    fun aHandThatLeansBackKeepsItsAnglesAndDistances() {
        val frame = files.getValue("v3/net-synthetic.json").first { it.name == "v3-features-wide-picture" }.input.frames.single()
        val (x0, y0, z0) = frame.hands[0].points[0]
        fun leaned(by: Double) = netFeatures(
            frame.copy(hands = frame.hands.map { h ->
                h.copy(points = h.points.map { (x, y, z) ->
                    val (up, deep) = y - y0 to (z - z0) * frame.aspect // the depth counts in picture widths, as x does
                    listOf(x, y0 + up * cos(by) - deep * sin(by), z0 + (up * sin(by) + deep * cos(by)) / frame.aspect)
                })
            }),
        )!!
        val flat = leaned(0.0)
        for (by in listOf(-0.7, 0.3, 0.9)) {
            val got = leaned(by)
            for (i in 40..74) assertEquals("number $i leaned $by", flat[i], got[i], 1e-9)
            assertEquals(1.0, sqrt((75..77).sumOf { got[it] * got[it] }), 1e-9) // where the hand points has length 1
            assertTrue("it does lean", abs(got[77]) > 0.2)
        }
    }

    /** The edge check reads x and y only, and a net whose units all lean one way would score an endless depth 1. */
    @Test
    fun aPointWithNoFiniteDepthIsNeverGood() {
        val frame = files.getValue("v3/net-synthetic.json").first { it.name == "v3-features-wide-picture" }.input.frames.single()
        val ones = NetLayer(List(2) { List(81) { 1.0 } }, listOf(0.0, 0.0))
        val net = NetChecker(3, listOf("sign-a", "sign-b"), List(81) { 0.0 }, List(81) { 1.0 }, ones, NetLayer(listOf(listOf(1.0, 1.0), listOf(-1.0, -1.0)), listOf(0.0, 0.0)), 0.6, NetHold(1000.0, 250.0, 5, 0.75, 1.0))
        val test = Judge.frameTest(SignEntry("hold", 0.6, 0.0, 1000.0, emptyList(), emptyList(), net = net), n)
        assertTrue("this net takes the hand as it is", test(frame).good)
        for (deep in listOf(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN)) for (at in 0..20) {
            val bad = frame.copy(hands = frame.hands.map { h -> h.copy(points = h.points.mapIndexed { i, q -> if (i == at) listOf(q[0], q[1], deep) else q }) })
            assertFalse("point $at at depth $deep", test(bad).good)
        }
    }

    /** FR-41: an answer names no other sign. */
    @Test
    fun everyAnswerIsOnlyAKindAHintOrAReasonFromTheClosedLists() {
        val closed = MissHint.entries.map { CheckAnswer.NotMatched(it) } + CannotSeeReason.entries.map { CheckAnswer.CannotSee(it) } +
            CheckAnswer.Matched
        assertTrue(judged.isNotEmpty())
        for (x in judged) {
            val a = judgeOf(x)
            assertTrue("${x.name}: $a", a in closed)
            assertTrue("${x.name}: $a names a sign", "sign-" !in a.toString())
        }
    }

    @Test
    fun anUnknownCheckerVersionIsRefused() {
        for (v in listOf("4", "0", "-1", "3.5", "\"x\"", "null")) {
            assertThrows(v, IllegalArgumentException::class.java) { Judge.checkerFrom("""{"version": $v, "signs": {}}""") }
        }
        assertThrows(IllegalArgumentException::class.java) { Judge.checkerFrom("""{"signs": {}}""") }
        for (v in 1..2) assertEquals(v, Judge.checkerFrom("""{"version": $v, "signs": {}}""").version)
    }

    @Test
    fun theCommittedCheckerLoads() {
        val file = Judge.checkerFrom(File("../../shared/models/checker.json").readText())
        assertEquals(3, file.version)
        assertEquals(26, file.signs.size) // A to Z
        assertTrue(wellFormed(file))
        for ((sign, e) in file.signs) assertEquals(sign, sign == "sign-j" || sign == "sign-z", e.net != null && e.move != null)
    }

    /** As judge.ts: it throws, and a per-frame test throws only once a usable frame is tested. */
    @Test
    fun aLookAlikeMissingFromOthersActsAsOnTheWebsite() {
        val input = judged.first { it.name == "hold-matches-inside-line-for-hold-time" }.input
        val others = input.others - "sign-b"
        val test = Judge.frameTest(input.checker!!, n, others)
        assertEquals(FrameMark(0.0, 0.6, usable = false, good = false), test(HandFrame(0.0, 0.6, hands = emptyList())))
        val thrown = listOf(
            assertThrows(IllegalStateException::class.java) { test(input.frames[0]) },
            assertThrows(IllegalStateException::class.java) { Judge.judge(input.checker, input.frames, n, others) },
        )
        for (e in thrown) assertEquals("no entry for look-alike sign-b", e.message)
        val noHand = listOf(HandFrame(0.0, 0.6, hands = emptyList()))
        assertEquals(CheckAnswer.CannotSee(CannotSeeReason.NO_HAND), Judge.judge(input.checker, noHand, n, others))

        // A move sign: can't-see with one usable frame, a throw from two on.
        val move = judged.first { it.name == "move-j-matches" }.input
        assertTrue(Judge.judge(move.checker!!, move.frames.take(1), n) is CheckAnswer.CannotSee)
        val e = assertThrows(IllegalStateException::class.java) { Judge.judge(move.checker, move.frames, n) }
        assertEquals("no entry for look-alike sign-z", e.message)
    }

    /** JSON may write 1e999; read as Infinity, a pass line of it would pass any hand. */
    @Test
    fun aNumberThatIsNotFiniteIsRefused() {
        fun file(passLine: String) = """{"version": 1, "signs": {"sign-a": {"kind": "hold", "passLine": $passLine, "gap": 1,
            "holdMs": 300, "lookAlikes": [], "examples": []}}}"""
        assertEquals(1.0, Judge.checkerFrom(file("1")).signs.getValue("sign-a").passLine, 0.0)
        assertThrows(IllegalArgumentException::class.java) { Judge.checkerFrom(file("1e999")) }
    }

    /** A frame written into a log or an error by mistake shows no hand point and no brightness. */
    @Test
    fun aFrameAndAHandPrintNoNumbers() {
        val frame = judged.first { it.name == "move-j-matches" }.input.frames[0]
        assertEquals("HandFrame Hand", "$frame ${frame.hands[0]}")
    }
}
