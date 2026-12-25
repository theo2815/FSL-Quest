package ph.fslquest.signcheck

/** How fast one camera step was, in numbers only: the twin of `step` in webchecker.ts. Times are in ms, on one clock. */
internal class StepSpeed(private val asked: Long) {
    private var first = 0L
    private var count = 0

    /** A checked frame, at [now]. */
    fun frame(now: Long) {
        if (count++ == 0) first = now
    }

    /** No frame is -1, never a made-up time; the first frame starts the count, so one frame alone has no rate. */
    fun tell(end: Long, stats: (readyMs: Long, fps: Double) -> Unit) =
        stats(if (count > 0) first - asked else -1, if (count > 1 && end > first) (count - 1) * 1000.0 / (end - first) else 0.0)
}
