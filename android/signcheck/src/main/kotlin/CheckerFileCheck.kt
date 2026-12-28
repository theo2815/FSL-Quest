package ph.fslquest.signcheck

import kotlin.math.abs
import kotlin.math.hypot

private fun finite(list: List<Double>, size: Int) = list.size == size && list.all { it.isFinite() }

private fun positive(v: Double) = v.isFinite() && v > 0

/**
 * Whether the app may trust a checker file: a line-by-line copy of wellFormed in web/src/lib/signcheck/webchecker.ts, whose
 * comment has the reasons (RG-5, RG-5b). A bad file fails closed: a pass line of Infinity, say, would pass any hand.
 */
fun wellFormed(file: CheckerFile): Boolean {
    if (file.version == 3) return file.net != null && wellFormed(file.net)
    if (file.version != 1 && file.version != 2) return false
    return file.signs.values.all { e ->
        val move = e.kind == "move"
        (move || e.kind == "hold") &&
            positive(e.passLine) &&
            positive(e.gap) &&
            (if (move) e.holdMs.isFinite() && e.holdMs >= 0 else positive(e.holdMs)) &&
            e.examples.isNotEmpty() &&
            e.examples.all { finite(it, 63) } &&
            (if (move) {
                e.minMove != null && positive(e.minMove) &&
                    !e.pathExamples.isNullOrEmpty() && e.pathExamples.all { p -> p.size == 16 && p.all { finite(it, 2) } }
            } else {
                e.minMove == null && e.pathExamples == null
            }) &&
            e.lookAlikes.all { it in file.signs } &&
            (if (file.version == 2) {
                e.spread != null && finite(e.spread, 63) && e.spread.all { it >= 1e-6 } && e.depthWeight != null && e.depthWeight in 0.0..1.0
            } else {
                e.spread == null && e.depthWeight == null
            })
    }
}

/** A version 3 file, by the rules of checker_faults in tools/content.py. Its reader has refused another or a missing field. */
private fun wellFormed(net: NetChecker): Boolean {
    val units = net.hidden.weights.size
    val letters = net.letters.size
    fun sized(layer: NetLayer, rows: Int, numbers: Int) =
        layer.weights.size == rows && layer.weights.all { finite(it, numbers) } && finite(layer.bias, rows)
    return letters >= 2 && net.letters.toSet().size == letters &&
        finite(net.mean, 81) && finite(net.spread, 81) && net.spread.all { it >= 1e-6 } &&
        units >= 1 && sized(net.hidden, units, 81) && sized(net.output, letters, units) &&
        net.passLine in 0.5..1.0 &&
        positive(net.hold.holdMs) && positive(net.hold.forgiveMs) && net.hold.minGood >= 1 && positive(net.hold.goodShare) && net.hold.goodShare <= 1 &&
        positive(net.hold.leadMs) && net.hold.leadMs <= 10000 &&
        (net.moves == null || wellFormed(net.moves, net.letters))
}

/** The signs that move (SC-ALPHABET-1): the same care, and no sign that is also a letter. */
private fun wellFormed(m: NetMoves, letters: List<String>): Boolean =
    listOf(m.maxMs, m.gapMs, m.restMs, m.step, m.cost, m.minMove, m.maxMove, m.maxBefore, m.handLine).all { positive(it) } && m.maxMs <= 10000 &&
        listOf(m.cost, m.handLine).all { it <= 1 } && m.signs.isNotEmpty() &&
        m.signs.all { s ->
            s.point in 0..20 && s.strokes.size == 3 && s.strokes.all { finite(it, 2) && abs(hypot(it[0], it[1]) - 1) < 1e-3 } &&
                s.minShare.size == 3 && s.minShare.all { positive(it) } && s.minBend.size == 2 && s.minPalm.isFinite() &&
                positive(s.passLine) && (listOf(s.passLine, s.minCos) + s.minShare + s.minBend).all { it in 0.0..1.0 } &&
                finite(s.hand.weights, 35) && s.hand.bias.isFinite()
        } &&
        (letters + m.signs.map { it.sign }).let { it.toSet().size == it.size }
