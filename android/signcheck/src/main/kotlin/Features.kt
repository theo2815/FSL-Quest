package ph.fslquest.signcheck

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

// The numbers the judge measures: a line-by-line copy of web/src/lib/signcheck/judge.ts, whose header has the maths.

private const val PATH_POINTS = 16

internal fun size(h: Hand): Double {
    val xs = h.points.map { it[0] }
    val ys = h.points.map { it[1] }
    return maxOf(xs.max() - xs.min(), ys.max() - ys.min())
}

// The larger hand; the first one wins a tie.
internal fun mainHand(f: HandFrame): Hand? {
    var best: Hand? = null
    for (h in f.hands) if (best == null || size(h) > size(best)) best = h
    return best
}

internal fun scale(h: Hand, aspect: Double): Double =
    hypot(aspect * (h.points[9][0] - h.points[0][0]), h.points[9][1] - h.points[0][1])

internal fun frameFeatures(f: HandFrame): List<Double>? {
    val h = mainHand(f) ?: return null
    val a = f.aspect
    val s = scale(h, a)
    if (s == 0.0) return null
    val (x0, y0, z0) = h.points[0]
    val mirror = if (h.side == "left") -1 else 1
    return h.points.flatMap { p -> listOf(mirror * a * (p[0] - x0) / s, (p[1] - y0) / s, a * (p[2] - z0) / s) }
}

// The finger chains, thumb to pinky, and the points the thumb tip is measured to: tips, middle joints, knuckles.
private val CHAINS = listOf(listOf(0, 1, 2, 3, 4), listOf(0, 5, 6, 7, 8), listOf(0, 9, 10, 11, 12), listOf(0, 13, 14, 15, 16), listOf(0, 17, 18, 19, 20))
private val TOUCH = listOf(8, 12, 16, 20, 6, 10, 14, 18, 5, 9, 13, 17)

private data class Vec(val x: Double, val y: Double, val z: Double) {
    val length get() = sqrt(x * x + y * y + z * z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun div(by: Double) = Vec(x / by, y / by, z / by)
    infix fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    override fun toString() = "Vec" // as Hand: a hand point never reaches a log
}

/** The 81 numbers a version 3 checker reads, or null as frameFeatures and for a point that is not finite: the twin of net_features in ml/features.py, whose comment says which number is which. */
internal fun netFeatures(f: HandFrame): List<Double>? {
    // An endless depth would come out as a plain angle, and the net could take it for a sure letter.
    val v = frameFeatures(f)?.takeIf { v -> v.all { it.isFinite() } } ?: return null
    val p = v.chunked(3) { (x, y, z) -> Vec(x, y, z) }
    val s = p[9].length // at least 1: its x and y alone have length 1
    return buildList(81) {
        for (q in p.drop(1)) { add(q.x); add(q.y) }
        for (chain in CHAINS) for ((a, b, c) in chain.windowed(3)) {
            val u = p[a] - p[b]
            val w = p[c] - p[b]
            add(if (u.length == 0.0 || w.length == 0.0) PI else atan2((u cross w).length, u dot w))
        }
        val middle = p[9] / 2.0
        for (tip in listOf(4, 8, 12, 16, 20)) add((p[tip] - middle).length / s)
        for (t in TOUCH) add((p[4] - p[t]).length / s)
        for ((a, b) in listOf(8 to 12, 12 to 16, 16 to 20)) add((p[a] - p[b]).length / s)
        val points = p[9] / s
        val across = p[5] cross p[17]
        val faces = if (across.length > 0) across / across.length else Vec(0.0, 0.0, 0.0)
        for (v in listOf(points, faces)) { add(v.x); add(v.y); add(v.z) }
    }
}

fun normalize(frames: List<HandFrame>): List<Double> = frames.flatMap { frameFeatures(it).orEmpty() }

internal fun weights(entry: SignEntry): List<Double>? {
    val dw = entry.depthWeight ?: 1.0
    return entry.spread?.mapIndexed { i, s -> (if (i % 3 == 2) dw else 1.0) / s }
}

private fun distance(a: List<Double>, b: List<Double>, w: List<Double>?): Double {
    var sum = 0.0
    for (i in a.indices) {
        val d = (a[i] - b[i]) * (if (w != null) w[i] else 1.0)
        sum += d * d
    }
    return sqrt(sum)
}

internal fun nearest(features: List<Double>, examples: List<List<Double>>, w: List<Double>?): Double =
    examples.minOfOrNull { distance(features, it, w) } ?: Double.POSITIVE_INFINITY

private fun median(values: List<Double>): Double {
    val v = values.sorted()
    val mid = v.size / 2
    return if (v.size % 2 == 1) v[mid] else (v[mid - 1] + v[mid]) / 2
}

// The path of one point of the hand: the wrist, if not said.
fun pathFromFrames(frames: List<HandFrame>, point: Int = 0): List<List<Double>> {
    val kept = frames.mapNotNull { f -> mainHand(f)?.takeIf { scale(it, f.aspect) > 0 }?.let { it to f.aspect } }
    if (kept.size < 2) return emptyList()
    val m = median(kept.map { (h, a) -> scale(h, a) })
    val x0 = kept[0].second * kept[0].first.points[point][0]
    val y0 = kept[0].first.points[point][1]
    val pts = kept.map { (h, a) ->
        listOf((if (h.side == "left") -1 else 1) * (a * h.points[point][0] - x0) / m, (h.points[point][1] - y0) / m)
    }
    val along = mutableListOf(0.0)
    for (i in 1 until pts.size) along += along[i - 1] + hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1])
    val total = along.last()
    if (total == 0.0) return List(PATH_POINTS) { listOf(0.0, 0.0) }
    var j = 0
    return List(PATH_POINTS) { k ->
        val target = total * k / (PATH_POINTS - 1)
        while (j < pts.size - 2 && along[j + 1] < target) j++
        val seg = along[j + 1] - along[j]
        val u = if (seg > 0) (target - along[j]) / seg else 0.0
        listOf(pts[j][0] + u * (pts[j + 1][0] - pts[j][0]), pts[j][1] + u * (pts[j + 1][1] - pts[j][1]))
    }
}

fun pathLength(path: List<List<Double>>): Double {
    var sum = 0.0
    for (i in 1 until path.size) sum += hypot(path[i][0] - path[i - 1][0], path[i][1] - path[i - 1][1])
    return sum
}

fun pathDistance(a: List<List<Double>>, b: List<List<Double>>): Double {
    var sum = 0.0
    for (i in a.indices) sum += hypot(a[i][0] - b[i][0], a[i][1] - b[i][1])
    return sum / a.size
}
