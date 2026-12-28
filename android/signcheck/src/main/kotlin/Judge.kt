package ph.fslquest.signcheck

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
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
    @Transient val net: NetChecker? = null, // version 3 only: the net all letters share, and this letter's place in its scores
    @Transient val at: Int = 0,
    @Transient val move: NetMove? = null, // set for a sign of the net's moves, which has no place in the scores
)

@Serializable
data class NetLayer(val weights: List<List<Double>>, val bias: List<Double>)

@Serializable
data class NetHold(val holdMs: Double, val forgiveMs: Double, val minGood: Int, val goodShare: Double, val leadMs: Double)

@Serializable
data class NetHand(val weights: List<Double>, val bias: Double)

/** A sign that moves: the point of the hand whose path is read, the three strokes it makes, and its lines. */
@Serializable
data class NetMove(
    val sign: String,
    val point: Int,
    val strokes: List<List<Double>>,
    val passLine: Double,
    val minShare: List<Double>,
    val minCos: Double,
    val minBend: List<Double>,
    val minPalm: Double,
    val hand: NetHand,
)

@Serializable
data class NetMoves(
    val maxMs: Double,
    val gapMs: Double,
    val restMs: Double,
    val step: Double,
    val cost: Double,
    val minMove: Double,
    val maxMove: Double,
    val maxBefore: Double,
    val handLine: Double,
    val signs: List<NetMove>,
)

/** The whole version 3 file (SC-SMARTER-2a): one small net for all letters; shared/content/schemas/checker.schema.json says what each part holds. */
@Serializable
data class NetChecker(
    val version: Int,
    val letters: List<String>,
    val mean: List<Double>,
    val spread: List<Double>,
    val hidden: NetLayer,
    val output: NetLayer,
    val passLine: Double,
    val hold: NetHold,
    val moves: NetMoves? = null,
)

// A version 3 file reads into the same signs, one entry a letter, so the callers do not change.
@Serializable
data class CheckerFile(val version: Int, val signs: Map<String, SignEntry>, @Transient val net: NetChecker? = null)

// made: how many strokes of a moving sign are made at this frame, 0 to 3. leads: a letter of version 3 leads the last leadMs.
data class FrameMark(val t: Double, val light: Double, val usable: Boolean, val good: Boolean, val made: Int = 0, val leads: Boolean = true)

// last, good and all are the forgiving hold's: the last good frame's t, and the run's good frames and all its frames.
data class HoldRun(val start: Double?, val anyGood: Boolean, val passedAt: Double?, val last: Double = 0.0, val good: Int = 0, val all: Int = 0)

val HOLD_START = HoldRun(start = null, anyGood = false, passedAt = null)

/**
 * The judge: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has the maths). It passes the
 * examples of shared/rules/signcheck/ unchanged, as the website's and the Python judge do (NFR-52). The version 3 parts,
 * netScores, forgivingStep and moveTest, copy ml/judge.py; their examples are in the folder v3/.
 */
object Judge {
    // shortcut: a first guess, as judge.ts; retune both with the other signCheck values from the hand-check numbers (S3-31b)
    const val HINT_MARGIN = 2.0

    @Serializable
    private data class VersionOnly(val version: Int)

    private val anyFields = Json { ignoreUnknownKeys = true }

    /** Checks the version only: the real checker refuses a badly formed entry before the judge gets one (S3-28b). */
    fun checkerFrom(text: String): CheckerFile {
        if (anyFields.decodeFromString<VersionOnly>(text).version == 3) {
            val net = Json.decodeFromString<NetChecker>(text)
            require(net.moves != null || "moves" !in Json.parseToJsonElement(text).jsonObject) { "moves is null" }
            // No examples: judged as a version 2 entry by mistake, it would match nothing.
            val signs = net.letters.withIndex().associate { (i, s) ->
                s to SignEntry("hold", net.passLine, gap = 0.0, net.hold.holdMs, lookAlikes = emptyList(), examples = emptyList(), net = net, at = i)
            }
            // Its kind is hold because its frames are marked one by one, as a hold's are; it passes at the first good frame.
            val moving = net.moves?.signs.orEmpty().associate { m ->
                m.sign to SignEntry("hold", m.passLine, gap = 0.0, holdMs = 0.0, lookAlikes = emptyList(), examples = emptyList(), net = net, move = m)
            }
            return CheckerFile(3, signs + moving, net)
        }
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
        // The light first: in a dark room the tracker often finds no hand at all (dark-room-message-1). No frame at all is NaN: NO_HAND.
        if (frames.map { it.light }.average() < n.tooDarkBelow) return CannotSeeReason.TOO_DARK
        if (withHand.isEmpty()) return CannotSeeReason.NO_HAND
        val out = withHand.count { (_, h) -> !inside(h, n) }
        val far = withHand.count { (f, h) -> !near(f, h, n) }
        return if (out >= far) CannotSeeReason.PARTLY_OUT else CannotSeeReason.TOO_FAR
    }

    private fun lookAlikes(entry: SignEntry, others: Map<String, SignEntry>): List<SignEntry> =
        entry.lookAlikes.map { others[it] ?: error("no entry for look-alike $it") }

    private class Spot(val x: Double, val y: Double) {
        operator fun minus(o: Spot) = Spot(x - o.x, y - o.y)
        val length get() = hypot(x, y)
    }

    private class Kept(val t: Double, val tip: Spot, val palm: Double, val scale: Double, val left: Boolean, val hand: Double)

    private class Run(val score: Double, val along: List<Double>, val length: Double, val before: Double, val starts: List<Int>)

    private fun turn(a: Spot, b: Spot) = a.x * b.y - a.y * b.x

    private fun strokesMade(kept: List<Kept>, rule: NetMoves, move: NetMove): Int {
        val m = median(kept.map { it.scale })
        val flip = if (2 * kept.count { it.left } > kept.size) -1 else 1 // one side for the whole move: a side that flips would make the path jump
        val tip = kept.map { Spot(flip * it.tip.x / m, it.tip.y / m) }
        var best = List<Run?>(3) { null }
        var last = 0
        var way = 0.0 // made since the last rest
        for (b in 1 until tip.size) {
            val step = tip[b] - tip[last]
            if (!(step.length >= rule.step)) continue
            if (kept[b].t - kept[last].t > rule.restMs) { // after a rest the move starts again
                best = List(3) { null }
                way = 0.0
            }
            val old = best
            val at = last
            best = move.strokes.mapIndexed { j, stroke ->
                val before = if (j > 0) old[j - 1] else Run(0.0, listOf(0.0, 0.0, 0.0), 0.0, way, emptyList())
                val here = old[j]
                val from = if (here != null && !(before != null && before.score > here.score)) here
                else before?.let { Run(it.score, it.along, it.length, it.before, it.starts + at) }
                val along = step.x * stroke[0] + step.y * stroke[1]
                from?.let { r ->
                    Run(r.score + along - rule.cost * step.length, r.along.mapIndexed { i, v -> if (i == j) v + along else v }, r.length + step.length, r.before, r.starts)
                }
            }
            last = b
            way += step.length
        }
        fun made(j: Int): Boolean {
            val run = best[j] ?: return false
            val total = run.along.sum()
            val start = run.starts[0]
            val strokes = run.starts.mapIndexed { i, from -> tip[run.starts.getOrElse(i + 1) { last }] - tip[from] } // as made, start to end
            if (!(total >= rule.minMove * (j + 1) / 3 && total <= rule.maxMove && total >= move.passLine * run.length)) return false
            if (!(run.before <= rule.maxBefore * maxOf(total, rule.minMove))) return false
            if (!strokes.withIndex().all { (i, s) -> run.along[i] >= move.minShare[i] * total && run.along[i] >= move.minCos * s.length }) return false
            if (!(kept.drop(start).map { it.hand }.average() >= rule.handLine)) return false // a hand score that is no number never passes
            if (j < 2) return true
            val bends = (0..1).all { i ->
                val bend = turn(strokes[i], strokes[i + 1]) / (strokes[i].length * strokes[i + 1].length)
                val (a, b) = move.strokes[i] to move.strokes[i + 1]
                (if (a[0] * b[1] - a[1] * b[0] > 0) bend else -bend) >= move.minBend[i] // to the side the sign bends to
            }
            return bends && flip * (kept[last].palm - kept[start].palm) / (m * m) >= move.minPalm
        }
        return (listOf(2, 1, 0).firstOrNull { made(it) } ?: -1) + 1
    }

    /** How many strokes of the sign's move are made at this usable frame, 3 when it is whole. Called once per try, with every usable frame in turn. */
    private fun moveTest(net: NetChecker, rule: NetMoves, move: NetMove): (HandFrame, List<Double>) -> Int {
        var kept = emptyList<Kept>()
        return { f, feats ->
            val h = mainHand(f)!! // a usable frame has a hand
            fun spot(i: Int) = Spot(f.aspect * h.points[i][0], h.points[i][1])
            var z = move.hand.bias
            for (i in move.hand.weights.indices) z += move.hand.weights[i] * (feats[40 + i] - net.mean[40 + i]) / net.spread[40 + i]
            if (kept.isNotEmpty() && f.t - kept.last().t > rule.gapMs) kept = emptyList()
            kept = kept.filter { f.t - it.t <= rule.maxMs } +
                Kept(f.t, spot(move.point), turn(spot(5) - spot(0), spot(17) - spot(0)), scale(h, f.aspect), h.side == "left", 1 / (1 + exp(-z.coerceIn(-30.0, 30.0))))
            strokesMade(kept, rule, move)
        }
    }

    /**
     * Called once per try. The look-alikes and weights are built on the try's first usable frame, so a missing look-alike
     * throws only then, as judge does (a try with no usable frame still answers can't-see).
     */
    fun frameTest(entry: SignEntry, n: Numbers.SignCheck, others: Map<String, SignEntry> = emptyMap()): (HandFrame) -> FrameMark {
        val built by lazy { lookAlikes(entry, others) to weights(entry) } // the asked entry's weights, for its look-alikes' examples too
        val net = entry.net
        val moved = entry.move?.let { moveTest(net!!, net.moves!!, it) }
        var kept = emptyList<Pair<Double, List<Double>>>()
        return { f ->
            // a usable frame has features: its scale is above 0 (netFeatures also refuses a depth that is not finite)
            val feats = if (!isUsable(f, n)) null else if (net != null) netFeatures(f) else frameFeatures(f)
            if (feats == null) {
                FrameMark(f.t, f.light, usable = false, good = false)
            } else if (moved != null) {
                moved(f, feats).let { FrameMark(f.t, f.light, usable = true, good = it == 3, made = it) }
            } else if (net != null) {
                val scores = netScores(net, feats)
                val own = scores[entry.at]
                kept = kept.filter { f.t - it.first <= net.hold.leadMs } + (f.t to scores)
                val sums = scores.indices.map { i -> kept.sumOf { it.second[i] } }
                val leads = sums.all { sums[entry.at] >= it }
                FrameMark(f.t, f.light, usable = true, good = own >= net.passLine && scores.all { own >= it }, leads = leads) // a tie counts
            } else {
                val (alike, w) = built
                val own = nearest(feats, entry.examples, w)
                val good = own <= entry.passLine && alike.all { nearest(feats, it.examples, w) - own >= entry.gap }
                FrameMark(f.t, f.light, usable = true, good = good)
            }
        }
    }

    /** One mark further along the run, by the entry's own rule; a pass, once reached, is kept. Without a net, a frame that is not good resets it. */
    fun holdStep(run: HoldRun, m: FrameMark, entry: SignEntry): HoldRun {
        if (run.passedAt != null) return run
        if (entry.net != null && entry.move == null) return forgivingStep(run, m, entry.net.hold)
        if (!m.good) return run.copy(start = null)
        val start = run.start ?: m.t
        return HoldRun(start, anyGood = true, passedAt = if (m.t - start >= entry.holdMs) m.t else null)
    }

    /**
     * A version 3 run lives while no two good frames next to each other are more than forgiveMs apart; a bad frame inside it
     * counts in all. It passes at a good frame holdMs or more after its start, with enough good frames and share of good frames,
     * and only while the letter leads: over the usable frames of the last leadMs no other letter's mean score is higher.
     */
    private fun forgivingStep(run: HoldRun, m: FrameMark, hold: NetHold): HoldRun {
        val start = run.start?.takeIf { m.t - run.last <= hold.forgiveMs }
        if (!m.good) return run.copy(start = start, all = run.all + 1)
        val good = if (start == null) 1 else run.good + 1
        val all = if (start == null) 1 else run.all + 1
        val from = start ?: m.t
        val passed = m.t - from >= hold.holdMs && good >= hold.minGood && good >= hold.goodShare * all && m.leads
        return HoldRun(from, anyGood = true, passedAt = if (passed) m.t else null, last = m.t, good = good, all = all)
    }

    fun answerFromMarks(entry: SignEntry, frames: List<HandFrame>, marks: List<FrameMark>, n: Numbers.SignCheck): CheckAnswer {
        val usable = marks.filter { it.usable }
        if (usable.isEmpty()) return CheckAnswer.CannotSee(cantSeeReason(frames, n))
        val run = marks.fold(HOLD_START) { r, m -> holdStep(r, m, entry) }
        if (run.passedAt != null) return CheckAnswer.Matched
        val dim = usable.map { it.light }.average() < HINT_MARGIN * n.tooDarkBelow
        if (entry.move != null) {
            return CheckAnswer.NotMatched(if (dim) MissHint.MORE_LIGHT else if (marks.any { it.made > 0 }) MissHint.SIGN_SLOWER else MissHint.MAKE_THE_MOVE)
        }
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

/** Each letter's score, 0 to 1, in the order of the net's letters: the twin of net_scores in ml/judge.py. */
internal fun netScores(net: NetChecker, features: List<Double>): List<Double> {
    fun NetLayer.of(v: List<Double>) = weights.mapIndexed { j, row ->
        var sum = 0.0
        for (i in row.indices) sum += v[i] * row[i]
        sum + bias[j]
    }
    val x = features.mapIndexed { i, f -> (f - net.mean[i]) / net.spread[i] }
    val units = net.hidden.of(x).map { maxOf(0.0, it) }
    return net.output.of(units).map { 1 / (1 + exp(-it.coerceIn(-30.0, 30.0))) }
}
