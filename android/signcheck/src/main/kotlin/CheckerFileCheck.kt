package ph.fslquest.signcheck

private fun finite(list: List<Double>, size: Int) = list.size == size && list.all { it.isFinite() }

private fun positive(v: Double) = v.isFinite() && v > 0

/**
 * Whether the app may trust a checker file: a line-by-line copy of wellFormed in web/src/lib/signcheck/webchecker.ts, whose
 * comment has the reasons (RG-5, RG-5b). A bad file fails closed: a pass line of Infinity, say, would pass any hand.
 */
fun wellFormed(file: CheckerFile): Boolean {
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
