package ph.fslquest.signcheck

import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import ph.fslquest.core.Numbers

// How often a hold sign's run is stepped over the frames marked so far, as webchecker.ts.
const val POLL_MS = 250L

/**
 * One try: the twin of tryOnce in web/src/lib/signcheck/webchecker.ts. Make one for each try. [offer] may come from the
 * camera's thread, one frame at a time; [run] judges on its caller's. The frames live in run's own list and are dropped
 * when it returns (FR-42).
 */
class TryRunner(private val signs: Map<String, SignEntry>, private val n: Numbers.SignCheck, private val wait: suspend (Long) -> Unit) {
    @Volatile private var take: ((HandFrame) -> Unit)? = null

    /** A frame outside [run] is dropped. */
    fun offer(frame: HandFrame) {
        take?.invoke(frame)
    }

    /** Throws a CheckerError: LOAD for a checker file that cannot judge [sign], STOPPED when the camera or the checker ended, or no picture came. */
    suspend fun run(sign: String, windowMs: Long, cameraOn: () -> Boolean, stopped: () -> Boolean): CheckAnswer {
        val entry = signs[sign] ?: throw CheckerError(CheckerFailure.LOAD)
        // Only ever added to, so an index below the size stays good while the camera's thread adds more.
        val frames = Collections.synchronizedList(mutableListOf<HandFrame>())
        // A hold sign's frames are marked once each, as they come (F-461): the poll and the answer read the same marks.
        val test = if (entry.kind == "hold") Judge.frameTest(entry, n, signs) else null
        val marks = Collections.synchronizedList(mutableListOf<FrameMark>())
        // A throw while marking (a look-alike with no entry, say) or a misshapen hand is kept and ends the try in LOAD: never a pass.
        val broken = AtomicBoolean()
        // A hold sign passes as soon as its run does: more frames never break a run that passed (Judge.holdStep).
        var held = HOLD_START
        var stepped = 0
        fun heldAlready(): Boolean {
            while (stepped < marks.size && held.passedAt == null) held = Judge.holdStep(held, marks[stepped++], entry)
            return held.passedAt != null
        }
        try {
            take = { f ->
                frames += f
                if (f.hands.any { h -> h.points.size != 21 || h.points.any { it.size != 3 } }) broken.set(true)
                if (test != null && !broken.get()) {
                    try {
                        marks += test(f)
                    } catch (_: Exception) {
                        broken.set(true)
                    }
                }
            }
            var left = windowMs
            while (left > 0 && !stopped() && cameraOn()) {
                wait(minOf(POLL_MS, left))
                left -= POLL_MS
                if (test != null && heldAlready()) break
            }
        } finally {
            take = null
        }
        // A try that no picture reached (a frozen camera, a dead hand finder) stopped too: one picture is enough to be only slow.
        if (stopped() || !cameraOn() || frames.isEmpty()) throw CheckerError(CheckerFailure.STOPPED)
        if (broken.get()) throw CheckerError(CheckerFailure.LOAD)
        return try {
            // Copies: a frame still being marked when the try ended may yet add to the lists.
            if (test != null) Judge.answerFromMarks(entry, frames.toList(), marks.toList(), n) else Judge.judge(entry, frames.toList(), n, signs)
        } catch (_: Exception) {
            throw CheckerError(CheckerFailure.LOAD)
        }
    }
}
