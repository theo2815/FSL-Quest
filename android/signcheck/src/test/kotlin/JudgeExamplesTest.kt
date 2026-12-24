package ph.fslquest.signcheck

import java.io.File
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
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
        val usable: List<Boolean>? = null,
        val good: List<Boolean>? = null,
        val passedAt: Double? = null,
    )

    @Serializable
    private data class Example(val name: String, val why: String? = null, val input: Input, val expect: Expect)

    @Serializable
    private data class Examples(val examples: List<Example>)

    private val json = Json { ignoreUnknownKeys = true }
    private val n = Json.decodeFromString<Numbers>(File("../../shared/rules/numbers.json").readText()).signCheck
    private val files = File("../../shared/rules/signcheck").listFiles().orEmpty()
        .filter { it.name.endsWith(".json") && !it.name.endsWith(".hands.json") }.sortedBy { it.name }
        .associate { it.name to json.decodeFromString<Examples>(it.readText()).examples }
    private val judged = files.values.flatten().filter { it.input.op != "features" }

    // The word map to the website's answers; no else, so a new word stops the build here.
    private fun words(a: CheckAnswer): String = when (a) {
        CheckAnswer.Matched -> "matched"
        is CheckAnswer.NotMatched -> "not-matched " + when (a.hint) {
            MissHint.MORE_LIGHT -> "light"
            MissHint.MOVE_CLOSER_OR_FARTHER -> "distance"
            MissHint.SIGN_SLOWER -> "slower"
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
            when (input.op) {
                "features" -> {
                    val got = normalize(input.frames)
                    val want = expect.features!!
                    if (got.size != want.size) compare("${got.size} numbers", "${want.size} numbers")
                    else got.indices.firstOrNull { !(abs(got[it] - want[it]) <= 1e-9) }
                        ?.let { compare("features[$it] = ${got[it]}", want[it]) }
                }
                "frames" -> {
                    val marks = input.frames.map(Judge.frameTest(input.checker!!, n, input.others))
                    val run = marks.fold(HOLD_START) { r, m -> Judge.holdStep(r, m, input.checker.holdMs) }
                    compare(marks.map { it.usable }, expect.usable!!)
                    compare(marks.map { it.good }, expect.good!!)
                    compare(run.passedAt, expect.passedAt)
                }
                "judge" -> compare(words(judgeOf(x)), listOfNotNull(expect.answer!!, expect.reason, expect.hint).joinToString(" "))
                else -> error("$file: ${x.name}: unknown op ${input.op}")
            }
            ran.merge(input.op, 1, Int::plus)
        }
        println("INFO signcheck examples: $ran")
        assertEquals(emptyList<String>(), problems)
        val four = setOf("frames-synthetic.json", "hold-synthetic.json", "move-synthetic.json", "reasons-synthetic.json")
        assertTrue("${files.keys}", files.keys.containsAll(four) && files.values.all { it.isNotEmpty() })
        assertEquals(files.values.sumOf { it.size }, ran.values.sum())
        assertEquals(setOf("judge", "features", "frames"), ran.keys)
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
        for (v in listOf("3", "0", "-1", "\"x\"", "null")) {
            assertThrows(v, IllegalArgumentException::class.java) { Judge.checkerFrom("""{"version": $v, "signs": {}}""") }
        }
        assertThrows(IllegalArgumentException::class.java) { Judge.checkerFrom("""{"signs": {}}""") }
        for (v in 1..2) assertEquals(v, Judge.checkerFrom("""{"version": $v, "signs": {}}""").version)
    }

    @Test
    fun theCommittedCheckerLoads() {
        val file = Judge.checkerFrom(File("../../shared/models/checker.json").readText())
        assertEquals(2, file.version)
        assertTrue(file.signs.isNotEmpty())
        for ((sign, e) in file.signs) assertTrue(sign, e.spread?.size == 63 && e.depthWeight != null)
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
