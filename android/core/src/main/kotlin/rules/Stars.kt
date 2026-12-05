package ph.fslquest.core.rules

import ph.fslquest.core.Numbers

/** FR-57: the stars of a Quick Quiz, in whole numbers so 59.9% is never rounded up. A total of 0 gives 0. */
fun starsFor(correct: Int, total: Int, n: Numbers): Int {
    if (total <= 0) return 0
    fun reached(percent: Int) = correct * 100 >= total * percent
    return when {
        reached(n.stars.three) -> 3
        reached(n.stars.two) -> 2
        reached(n.stars.one) -> 1
        else -> 0
    }
}
