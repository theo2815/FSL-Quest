package ph.fslquest.core.rules

import ph.fslquest.core.Numbers

/** FR-30: Sign Check opens after a Quick Quiz at numbers.json quizGate percent, in whole numbers. A total of 0 keeps it closed. */
fun gateOpen(correct: Int, total: Int, n: Numbers): Boolean = total > 0 && correct * 100 >= total * n.quizGate
