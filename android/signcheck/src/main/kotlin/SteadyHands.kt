package ph.fslquest.signcheck

// The website's value (STEADY_MS in web/src/lib/signcheck/steady.ts), suggested there.
private const val GONE_MS = 250

/**
 * Whether a hand is in view, for the Ready words only (camera-steady-android), as the website's steady.ts: seen from its
 * first frame, and gone once no frame had a hand for a quarter of a second, so one lost frame never flips the words. The
 * judge reads its own frames, never this. It is told by frames alone, with no timer: when they stop, the last words stay.
 * It keeps no hand and no frame (FR-42).
 */
class SteadyHands {
    private var seen = false
    private var lost: Double? = null // since when no frame had a hand

    /** Every frame, at [t] ms: whether it has a [hand]. True while a hand counts as seen. */
    fun frame(hand: Boolean, t: Double): Boolean {
        if (hand) {
            seen = true
            lost = null
        } else if (seen) {
            val since = lost ?: t.also { lost = it }
            if (t - since >= GONE_MS) {
                seen = false
                lost = null
            }
        }
        return seen
    }
}
