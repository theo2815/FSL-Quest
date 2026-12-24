package ph.fslquest.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class QuizKind {
    @SerialName("watch-pick") WATCH_PICK,
    @SerialName("match") MATCH,
}

/** One question. For a Match board, options are its pair signs and sign is the first of them. The shared examples write no id. */
@Serializable
data class QuizItem(val id: String = "", val kind: QuizKind, val sign: SignId, val options: List<SignId>)

/** activity is quick, challenge or final; the lists are the lesson's, the topic's and the card's signs (quiz-build.json); cameraCount: a Final Quest's camera items. */
@Serializable
data class QuizInput(val activity: String, val lesson: List<SignId>, val topic: List<SignId>, val card: List<SignId>, val cameraCount: Int? = null)

/**
 * FR-28, FR-34, FR-128: the questions of a Quick Quiz, a Challenge or a Final Quest, as shared/rules/quiz-build.json
 * says. A short list is asked round again; a Match board is one question.
 */
fun buildQuiz(i: QuizInput, n: Numbers, rng: Rng): List<QuizItem> {
    val asked = when (i.activity) {
        "quick" -> i.lesson
        "challenge" -> i.topic
        else -> i.card
    }
    val count = when {
        i.activity == "quick" -> n.quizSize.quick
        i.activity == "challenge" -> i.topic.size.coerceIn(n.quizSize.challenge.min, n.quizSize.challenge.max)
        (i.cameraCount ?: 0) > 0 -> maxOf(0, n.quizSize.finalQuest.max - i.cameraCount!!)
        else -> i.card.size.coerceIn(n.quizSize.finalQuest.min, n.quizSize.finalQuest.max)
    }
    // k signs from the lists in order, never `not` or one already picked.
    fun pick(k: Int, lists: List<List<SignId>>, not: SignId): MutableList<SignId> {
        val picked = mutableListOf<SignId>()
        for (list in lists) {
            val left = list.filter { it != not && it !in picked }.toMutableList()
            while (picked.size < k && left.isNotEmpty()) {
                val s = left[rng.int(left.size)]
                picked += s
                left.removeAll { it == s }
            }
        }
        return picked
    }
    val deck = ArrayDeque<SignId>()
    return List(count) { q ->
        if (deck.isEmpty()) {
            val d = asked.toMutableList()
            for (j in d.lastIndex downTo 1) {
                val r = rng.int(j + 1)
                d[j] = d[r].also { d[r] = d[j] }
            }
            deck += d
        }
        val sign = deck.removeFirst()
        val id = "q${q + 1}"
        if ((q + 1) % n.quizBuild.matchOneIn == 0) {
            QuizItem(id, QuizKind.MATCH, sign, listOf(sign) + pick(n.quizBuild.matchPairs - 1, listOf(asked, i.topic, i.card), sign))
        } else {
            val options = pick(n.quizBuild.watchPickOptions - 1, listOf(i.topic, i.card), sign)
            options.add(rng.int(options.size + 1), sign)
            QuizItem(id, QuizKind.WATCH_PICK, sign, options)
        }
    }
}

/** FR-28 (D5c): a Match board is right only when it has pairs and every pair was right the first time. */
fun matchRight(firstTryRight: List<Boolean>): Boolean = firstTryRight.isNotEmpty() && firstTryRight.all { it }
