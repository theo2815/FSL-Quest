package ph.fslquest.signcheck

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ph.fslquest.core.Numbers

// side is left or right; points are 21 of x, y, z, in image coordinates 0 to 1.
@Serializable
data class Hand(val side: String, val points: List<List<Double>>) {
    override fun toString() = "Hand" // a hand point never reaches a log or an error text
}

// t in milliseconds; light is the frame's mean brightness 0 to 1; aspect is the picture's width / height.
@Serializable
data class HandFrame(val t: Double, val light: Double, val aspect: Double = 1.0, val hands: List<Hand>) {
    override fun toString() = "HandFrame"
}

// kind is hold or move. Only a move has pathExamples and minMove, only a version 2 entry spread and depthWeight.
@Serializable
data class SignEntry(
    val kind: String,
    val passLine: Double,
    val gap: Double,
    val holdMs: Double,
    val lookAlikes: List<String>,
    val examples: List<List<Double>>,
    val pathExamples: List<List<List<Double>>>? = null,
    val minMove: Double? = null,
    val spread: List<Double>? = null,
    val depthWeight: Double? = null,
)

@Serializable
data class CheckerFile(val version: Int, val signs: Map<String, SignEntry>)

data class FrameMark(val t: Double, val light: Double, val usable: Boolean, val good: Boolean)

data class HoldRun(val start: Double?, val anyGood: Boolean, val passedAt: Double?)

val HOLD_START = HoldRun(start = null, anyGood = false, passedAt = null)

/**
 * The judge: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has the maths). It passes the
 * examples of shared/rules/signcheck/ unchanged, as the website's and the Python judge do (NFR-52).
 */
object Judge {
    // shortcut: a first guess, as judge.ts; retune both with the other signCheck values from the hand-check numbers (S3-31b)
    const val HINT_MARGIN = 2.0

    /** Checks the version only: the real checker refuses a badly formed entry before the judge gets one (S3-28b). */
    fun checkerFrom(text: String): CheckerFile {
        val file = Json.decodeFromString<CheckerFile>(text)
        require(file.version == 1 || file.version == 2) { "checker version ${file.version}" }
        return file
    }

    private fun inside(h: Hand, n: Numbers.SignCheck): Boolean {
        val range = n.edgeMargin..1 - n.edgeMargin
        return h.points.all { it[0] in range && it[1] in range }
    }

    private fun near(f: HandFrame, h: Hand, n: Numbers.SignCheck) = size(h) >= n.tooFarBelow && scale(h, f.aspect) > 0

    private fun isUsable(f: HandFrame, n: Numbers.SignCheck): Boolean {
        val h = mainHand(f)
        return h != null && f.light >= n.tooDarkBelow && inside(h, n) && near(f, h, n)
    }

    fun cantSeeReason(frames: List<HandFrame>, n: Numbers.SignCheck): CannotSeeReason {
        val withHand = frames.mapNotNull { f -> mainHand(f)?.let { f to it } }
        if (withHand.isEmpty()) return CannotSeeReason.NO_HAND
        if (frames.map { it.light }.average() < n.tooDarkBelow) return CannotSeeReason.TOO_DARK
        val out = withHand.count { (_, h) -> !inside(h, n) }
        val far = withHand.count { (f, h) -> !near(f, h, n) }
        return if (out >= far) CannotSeeReason.PARTLY_OUT else CannotSeeReason.TOO_FAR
    }

    private fun lookAlikes(entry: SignEntry, others: Map<String, SignEntry>): List<SignEntry> =
        entry.lookAlikes.map { others[it] ?: error("no entry for look-alike $it") }

    /**
     * Called once per try. The look-alikes and weights are built on the try's first usable frame, so a missing look-alike
     * throws only then, as judge does (a try with no usable frame still answers can't-see).
     */
    fun frameTest(entry: SignEntry, n: Numbers.SignCheck, others: Map<String, SignEntry> = emptyMap()): (HandFrame) -> FrameMark {
        val built by lazy { lookAlikes(entry, others) to weights(entry) } // the asked entry's weights, for its look-alikes' examples too
        return { f ->
            val feats = if (isUsable(f, n)) frameFeatures(f) else null // a usable frame always has features: its scale is above 0
            if (feats == null) {
                FrameMark(f.t, f.light, usable = false, good = false)
            } else {
                val (alike, w) = built
                val own = nearest(feats, entry.examples, w)
                val good = own <= entry.passLine && alike.all { nearest(feats, it.examples, w) - own >= entry.gap }
                FrameMark(f.t, f.light, usable = true, good = good)
            }
        }
    }

    /** One mark further along the run: a frame that is not good resets it; a pass, once reached, is kept. */
    fun holdStep(run: HoldRun, m: FrameMark, holdMs: Double): HoldRun {
        if (run.passedAt != null) return run
        if (!m.good) return run.copy(start = null)
        val start = run.start ?: m.t
        return HoldRun(start, anyGood = true, passedAt = if (m.t - start >= holdMs) m.t else null)
    }

    fun answerFromMarks(entry: SignEntry, frames: List<HandFrame>, marks: List<FrameMark>, n: Numbers.SignCheck): CheckAnswer {
        val usable = marks.filter { it.usable }
        if (usable.isEmpty()) return CheckAnswer.CannotSee(cantSeeReason(frames, n))
        val run = marks.fold(HOLD_START) { r, m -> holdStep(r, m, entry.holdMs) }
        if (run.passedAt != null) return CheckAnswer.Matched
        val dim = usable.map { it.light }.average() < HINT_MARGIN * n.tooDarkBelow
        return CheckAnswer.NotMatched(
            if (run.anyGood) MissHint.SIGN_SLOWER else if (dim) MissHint.MORE_LIGHT else MissHint.MOVE_CLOSER_OR_FARTHER,
        )
    }

    fun judge(entry: SignEntry, frames: List<HandFrame>, n: Numbers.SignCheck, others: Map<String, SignEntry> = emptyMap()): CheckAnswer {
        if (entry.kind == "hold") return answerFromMarks(entry, frames, frames.map(frameTest(entry, n, others)), n)
        val usable = frames.filter { isUsable(it, n) }
        if (usable.size < 2) return CheckAnswer.CannotSee(cantSeeReason(frames, n))
        val alike = lookAlikes(entry, others)
        val dim = usable.map { it.light }.average() < HINT_MARGIN * n.tooDarkBelow
        return judgeMove(entry, usable, alike, dim, weights(entry))
    }

    private fun judgeMove(entry: SignEntry, usable: List<HandFrame>, alike: List<SignEntry>, dim: Boolean, w: List<Double>?): CheckAnswer {
        val minMove = entry.minMove ?: 0.0
        var bestOwnShape = Double.POSITIVE_INFINITY
        var bestFrame = emptyList<Double>()
        for (f in usable) {
            val feats = frameFeatures(f) ?: continue
            val own = nearest(feats, entry.examples, w)
            if (own < bestOwnShape) {
                bestOwnShape = own
                bestFrame = feats
            }
        }
        val path = pathFromFrames(usable)
        val len = pathLength(path)
        fun pathTo(refs: List<List<List<Double>>>) = refs.minOfOrNull { pathDistance(path, it) } ?: Double.POSITIVE_INFINITY
        val ownPath = if (path.isNotEmpty()) pathTo(entry.pathExamples.orEmpty()) else Double.POSITIVE_INFINITY
        val clear = alike.all { o ->
            if (o.kind == "move" && !o.pathExamples.isNullOrEmpty()) pathTo(o.pathExamples) - ownPath >= entry.gap
            else nearest(bestFrame, o.examples, w) - bestOwnShape >= entry.gap
        }
        if (bestOwnShape <= entry.passLine && len >= minMove && ownPath <= entry.passLine && clear) return CheckAnswer.Matched
        return CheckAnswer.NotMatched(
            if (dim) MissHint.MORE_LIGHT else if (len < minMove) MissHint.SIGN_SLOWER else MissHint.MOVE_CLOSER_OR_FARTHER,
        )
    }
}
