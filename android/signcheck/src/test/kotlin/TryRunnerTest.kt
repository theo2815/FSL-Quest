package ph.fslquest.signcheck

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ph.fslquest.core.Numbers

/** One try over synthetic frames: the twin of the tryOnce cases of webchecker.test.ts. Each wait ends at once. */
class TryRunnerTest {
    @Serializable
    private data class Input(val sign: String, val checker: SignEntry? = null, val others: Map<String, SignEntry> = emptyMap(), val frames: List<HandFrame>) {
        val signs get() = others + (sign to checker!!)
    }

    @Serializable
    private data class Example(val name: String, val input: Input)

    @Serializable
    private data class Examples(val examples: List<Example>)

    private val json = Json { ignoreUnknownKeys = true }
    private val n = json.decodeFromString<Numbers>(File("../../shared/rules/numbers.json").readText()).signCheck

    private fun example(file: String, name: String) =
        json.decodeFromString<Examples>(File("../../shared/rules/signcheck/$file").readText()).examples.first { it.name == name }.input

    private val matched = example("hold-synthetic.json", "hold-matches-inside-line-for-hold-time")
    private val lookAlike = example("hold-synthetic.json", "hold-look-alike-pose-not-matched")
    private val move = example("move-synthetic.json", "move-j-matches")

    private val noHand = HandFrame(0.0, 0.5, hands = emptyList())
    private var cameraOn = true
    private var stopped = false
    private val waits = mutableListOf<Long>()

    /** Runs one try; [during] is what happens in each wait, counted from 0. By default every frame comes in the first one. */
    private suspend fun tryOf(
        x: Input,
        windowMs: Long,
        signs: Map<String, SignEntry> = x.signs,
        sign: String = x.sign,
        during: (TryRunner, Int) -> Unit = { r, poll -> if (poll == 0) x.frames.forEach(r::offer) },
    ): CheckAnswer {
        waits.clear()
        lateinit var runner: TryRunner
        runner = TryRunner(signs, n) { ms ->
            waits += ms
            during(runner, waits.size - 1)
        }
        return runner.run(sign, windowMs, { cameraOn }, { stopped })
    }

    private suspend fun failureOf(block: suspend () -> CheckAnswer): CheckerFailure? {
        try {
            fail("expected a CheckerError, got ${block()}")
        } catch (e: CheckerError) {
            return e.failure
        }
        return null
    }

    @Test
    fun `a hold sign whose good run completes early is matched before the window ends`() = runTest {
        assertEquals(CheckAnswer.Matched, tryOf(matched, 8000))
        assertEquals(listOf(250L), waits)
    }

    @Test
    fun `a hold sign that never matches waits the whole window and answers not-matched`() = runTest {
        assertEquals(CheckAnswer.NotMatched(MissHint.MOVE_CLOSER_OR_FARTHER), tryOf(lookAlike, 1100))
        assertEquals(listOf(250L, 250L, 250L, 250L, 100L), waits)
    }

    @Test
    fun `a move sign is not resolved early`() = runTest {
        assertEquals(CheckAnswer.Matched, tryOf(move, 8000))
        assertEquals(List(32) { 250L }, waits)
    }

    /** Six frames (165 ms) a poll: the 300 ms run reaches holdMs only with frames of both polls. */
    @Test
    fun `a good run that spans two polls passes at the second poll`() = runTest {
        val answer = tryOf(matched, 8000) { r, poll -> matched.frames.drop(6 * poll).take(6).forEach(r::offer) }
        assertEquals(CheckAnswer.Matched, answer)
        assertEquals(listOf(250L, 250L), waits)
    }

    @Test
    fun `a camera that ends mid-try ends the try with STOPPED, not after the window`() = runTest {
        // Even with a run that is good already: a stopped try never passes.
        for (x in listOf(lookAlike, matched, move)) {
            cameraOn = true
            assertEquals(CheckerFailure.STOPPED, failureOf { tryOf(x, 8000) { r, _ -> x.frames.forEach(r::offer).also { cameraOn = false } } })
            assertEquals(listOf(250L), waits)
        }
        cameraOn = true
        assertEquals(CheckerFailure.STOPPED, failureOf { tryOf(matched, 8000) { r, _ -> matched.frames.forEach(r::offer).also { stopped = true } } })
        assertEquals(listOf(250L), waits)
    }

    @Test
    fun `a hold sign whose look-alike has no entry ends in LOAD, never matched`() = runTest {
        for (x in listOf(matched, move)) {
            assertEquals(CheckerFailure.LOAD, failureOf { tryOf(x, 1000, signs = x.signs - x.checker!!.lookAlikes.toSet()) })
            assertEquals(List(4) { 250L }, waits)
        }
    }

    /** The judge measures as many numbers as the hand has, so a short hand would be held against a part of each example. */
    @Test
    fun `a hand without 21 points of 3 numbers ends in LOAD, never matched`() = runTest {
        val broken = listOf<(Hand) -> Hand>(
            { it.copy(points = it.points.take(10)) },
            { it.copy(points = it.points + it.points.take(1)) },
            { h -> h.copy(points = h.points.map { it.take(2) }) },
        )
        for (x in listOf(matched, move)) for ((i, change) in broken.withIndex()) {
            val bad = x.copy(frames = x.frames.map { f -> f.copy(hands = f.hands.map(change)) })
            assertEquals("${x.sign} $i", CheckerFailure.LOAD, failureOf { tryOf(bad, 1000) })
        }
    }

    @Test
    fun `a sign with no entry in the checker file ends in LOAD`() = runTest {
        assertEquals(CheckerFailure.LOAD, failureOf { tryOf(matched, 8000, sign = "sign-zz") })
        assertEquals(emptyList<Long>(), waits)
    }

    @Test
    fun `no hand in any frame answers cannot-see NO_HAND`() = runTest {
        val answer = tryOf(matched, 1000) { r, _ -> r.offer(noHand) }
        assertEquals(CheckAnswer.CannotSee(CannotSeeReason.NO_HAND), answer)
        assertEquals(CheckAnswer.CannotSee(CannotSeeReason.NO_HAND), tryOf(matched, 1000) { _, _ -> })
    }

    /** FR-42: once the try is over (or before it began) nobody reads or keeps a frame, though the runner still exists. */
    @Test
    fun `a frame outside the try is never looked at`() = runTest {
        var reads = 0
        val hands = object : AbstractList<Hand>() {
            override val size get() = 0.also { reads++ }
            override fun get(index: Int) = error("no hand")
        }
        val frame = HandFrame(0.0, 0.5, hands = hands)
        val runner = TryRunner(matched.signs, n) {}
        runner.offer(frame)
        runner.run(matched.sign, 1000, { true }, { false })
        runner.offer(frame)
        // A stop cancels the try in the middle of a wait.
        val cancelled = TryRunner(matched.signs, n) { throw CancellationException() }
        try {
            fail("expected the cancellation, got ${cancelled.run(matched.sign, 1000, { true }, { false })}")
        } catch (_: CancellationException) {
        }
        cancelled.offer(frame)
        assertEquals(0, reads)
        tryOf(matched, 250) { r, _ -> r.offer(frame) }
        assertTrue("a frame inside the try is read", reads > 0)
    }
}
