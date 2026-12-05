package ph.fslquest.core.rules

import kotlinx.serialization.Serializable
import ph.fslquest.core.Numbers

/** What pointsFor reads. cameraItems is the number of camera items passed. */
@Serializable
data class PointsFacts(val quizCorrect: Int, val cameraItems: Int)

/** FR-55: the points of one run. */
fun pointsFor(i: PointsFacts, n: Numbers): Int = i.quizCorrect * n.points.quizAnswer + i.cameraItems * n.points.cameraItem
