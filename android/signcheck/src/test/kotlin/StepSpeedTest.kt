package ph.fslquest.signcheck

import org.junit.Assert.assertEquals
import org.junit.Test

/** The two numbers of a camera step (fslq-stats), as webchecker.test.ts has them. */
class StepSpeedTest {
    private fun said(asked: Long, end: Long, vararg frames: Long): Pair<Long, Double> {
        lateinit var out: Pair<Long, Double>
        StepSpeed(asked).apply { frames.forEach(::frame) }.tell(end) { readyMs, fps -> out = readyMs to fps }
        return out
    }

    @Test
    fun `ready is from asking for the camera to the first frame, and the rate is of the frames after it`() =
        assertEquals(812L to 15.0, said(1_000, 3_812, *LongArray(31) { 1_812L + it }))

    @Test
    fun `a step with no frame says -1 and 0, and one frame alone has no rate`() {
        assertEquals(-1L to 0.0, said(1_000, 9_000))
        assertEquals(500L to 0.0, said(1_000, 9_000, 1_500))
        assertEquals(500L to 0.0, said(1_000, 1_500, 1_500, 1_500))
    }
}
