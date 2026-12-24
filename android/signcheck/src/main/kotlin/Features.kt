package ph.fslquest.signcheck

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

fun pathFromFrames(frames: List<HandFrame>): List<List<Double>> {
    val kept = frames.mapNotNull { f -> mainHand(f)?.takeIf { scale(it, f.aspect) > 0 }?.let { it to f.aspect } }
    if (kept.size < 2) return emptyList()
    val m = median(kept.map { (h, a) -> scale(h, a) })
    val x0 = kept[0].second * kept[0].first.points[0][0]
    val y0 = kept[0].first.points[0][1]
    val pts = kept.map { (h, a) ->
        listOf((if (h.side == "left") -1 else 1) * (a * h.points[0][0] - x0) / m, (h.points[0][1] - y0) / m)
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
