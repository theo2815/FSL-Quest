package ph.fslquest.core

import ph.fslquest.core.rules.Best

/** FR-134 (F-198, F-199): Sign Check later is offered for a lesson that is completed (its quiz passed), whose Sign Check is
 *  not passed, and which has signs on the build's camera list. A lesson left at its camera step is not completed: its own
 *  saved run resumes there, as a camera-only run never sets completed (F-268). */
fun signCheckLater(best: Best?, cameraSigns: Int): Boolean = best?.quizPassed == true && best.completed && !best.signCheckPassed && cameraSigns > 0
