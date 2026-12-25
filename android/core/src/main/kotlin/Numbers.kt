package ph.fslquest.core

import kotlinx.serialization.Serializable

// Every number of shared/rules/numbers.json, and no other field. A rule reads its numbers from here.
@Serializable
data class Numbers(
    val version: Int,
    val stars: Stars,
    val quizGate: Int,
    val finalQuestPass: Int,
    val points: Points,
    val quizSize: QuizSize,
    val quizBuild: QuizBuild,
    val challenge: Challenge,
    val limits: Limits,
    val tries: Tries,
    val practice: Practice,
    val unlock: Unlock,
    val badges: Badges,
    val signCheck: SignCheck,
) {
    @Serializable data class Stars(val one: Int, val two: Int, val three: Int)
    @Serializable data class Points(val quizAnswer: Int, val cameraItem: Int)
    @Serializable data class Range(val min: Int, val max: Int)
    @Serializable data class QuizSize(val quick: Int, val challenge: Range, val finalQuest: Range, val finalQuestCamera: Int)
    @Serializable data class QuizBuild(val watchPickOptions: Int, val matchPairs: Int, val matchOneIn: Int)
    @Serializable data class Challenge(val closeCallPercent: Int)
    // syncItems, syncBytes, progressRows and personNameChars are proposed until confirmed by the owner (S4-08).
    @Serializable data class Limits(
        val nameChars: Int,
        val noteChars: Int,
        val lastMinuteSeconds: Int,
        val syncItems: Int,
        val syncBytes: Int,
        val progressRows: Int,
        val personNameChars: Int,
    )
    @Serializable data class Tries(val base: Int, val demoReplay: Boolean, val more: Int)
    @Serializable data class Practice(val setSize: Int, val mistakesKept: Int)
    @Serializable data class Unlock(val starsToOpenOtherCards: Int)
    @Serializable data class Badges(val cameraProSigns: Int)
    /** firstLoadLimitSeconds is the website's only: here the checker's files are inside the app, so nothing is downloaded. */
    @Serializable data class SignCheck(val loadLimitSeconds: Int, val firstLoadLimitSeconds: Int, val tryWindowSeconds: Int, val cameraOffWithinMs: Int, val tooDarkBelow: Double, val edgeMargin: Double, val tooFarBelow: Double)
}
