package ph.fslquest.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ph.fslquest.core.rules.Best

// What is open (F-183; FR-23, FR-25, FR-36, FR-48), the website's core/unlock.ts. Examples: shared/rules/unlock.json.

@Serializable
enum class StopKind {
    @SerialName("lesson") LESSON,
    @SerialName("challenge") CHALLENGE,
    @SerialName("final") FINAL,
}

/** A step of a course card: a lesson, a Challenge or the Final Quest, by its content ID. */
@Serializable
data class Stop(val id: String, val kind: StopKind)

/** The four course cards in the order Home shows them (FR-22). */
val CARDS: List<CardId> = listOf(CardId("alphabet"), CardId("everyday"), CardId("school"), CardId("health"))

/** A card's stops in order: each topic's lessons then its Challenge, and last the Final Quest. */
fun cardStops(c: Content, card: CardId): List<Stop> {
    val k = c.cards[card] ?: return emptyList()
    return k.topics.mapNotNull { c.topics[it] }.flatMap { tp ->
        tp.lessons.map { Stop(it.v, StopKind.LESSON) } + Stop(tp.challenge.id.v, StopKind.CHALLENGE)
    } + Stop(k.finalQuest.id.v, StopKind.FINAL)
}

/** The card a stop is on, or null for an ID the content does not have. */
fun cardOf(c: Content, stopId: String): CardId? = CARDS.firstOrNull { card -> cardStops(c, card).any { it.id == stopId } }

private fun Map<String, Best>.done(s: Stop) = this[s.id]?.completed == true

/** The first stop is open; another is open when the one before it is completed; a Final Quest when all before it are. */
fun unlockedStep(steps: List<Stop>, best: Map<String, Best>, ask: String): Boolean {
    val i = steps.indexOfFirst { it.id == ask }
    if (i <= 0) return i == 0
    return if (steps[i].kind == StopKind.FINAL) steps.take(i).all { best.done(it) } else best.done(steps[i - 1])
}

/** Alphabet is always open; another card when every Alphabet lesson has the stars numbers.json asks (no row is 0). */
fun unlockedCard(alphabetLessons: List<String>, best: Map<String, Best>, ask: CardId, n: Numbers): Boolean =
    ask == CARDS[0] || alphabetLessons.all { (best[it]?.stars ?: 0) >= n.unlock.starsToOpenOtherCards }

fun cardUnlocked(card: CardId, best: Map<String, Best>, c: Content, n: Numbers): Boolean {
    val alphabet = cardStops(c, CARDS[0]).filter { it.kind == StopKind.LESSON }.map { it.id }
    return card in c.cards && unlockedCard(alphabet, best, card, n)
}

/** A stop is open when its card is open and the step rule opens it; an unknown ID is never open. */
fun stopUnlocked(stopId: String, best: Map<String, Best>, c: Content, n: Numbers): Boolean {
    val card = cardOf(c, stopId) ?: return false
    return cardUnlocked(card, best, c, n) && unlockedStep(cardStops(c, card), best, stopId)
}
