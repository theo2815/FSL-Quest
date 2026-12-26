package ph.fslquest.signcheck

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Ready words stay still (camera-steady-android): frames of 50 ms, each with a hand or none. */
class SteadyHandsTest {
    private val hands = SteadyHands()
    private val told = mutableListOf<Pair<Int, Boolean>>() // each change, with its time

    private fun frames(from: Int, to: Int, hand: (Int) -> Boolean) {
        for (t in from until to step 50) {
            val now = hands.frame(hand(t), t.toDouble())
            if (now != (told.lastOrNull()?.second ?: false)) told += t to now
        }
    }

    @Test
    fun `a hand is seen at its first frame, and one lost frame or a short gap never takes it away`() {
        frames(0, 200) { false }
        frames(200, 5000) { it % 500 != 0 } // one frame lost, twice a second
        frames(5000, 5200) { false } // 200 ms
        frames(5200, 6000) { true }
        assertEquals(listOf(200 to true), told)
    }

    @Test
    fun `a hand that is really gone is told after a quarter of a second, and each gap is counted from its own start`() {
        frames(0, 1000) { true }
        frames(1000, 1200) { false }
        frames(1200, 1250) { true }
        frames(1250, 3000) { false }
        frames(3000, 3100) { true }
        assertEquals(listOf(0 to true, 1500 to false, 3000 to true), told)
    }
}
