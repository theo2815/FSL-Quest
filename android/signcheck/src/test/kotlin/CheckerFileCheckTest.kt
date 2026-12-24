package ph.fslquest.signcheck

import java.io.File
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
}
