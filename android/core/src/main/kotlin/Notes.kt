package ph.fslquest.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SignNote(val sign: SignId, val missed: Boolean, val missedAt: String?, val firstTryPass: Boolean)

@Serializable
enum class NoteEvent {
    @SerialName("missed") MISSED,
    @SerialName("right") RIGHT,
    @SerialName("first-try-pass") FIRST_TRY_PASS,
}

/**
 * FR-58, FR-67: a sign's note after one event. A miss in a quiz or a camera step puts it in the mistakes; the next right
 * answer anywhere, practice included, takes it out. A right answer for a sign with no note gives no note.
 */
fun applyNote(n: SignNote?, sign: SignId, ev: NoteEvent, at: String): SignNote? = when (ev) {
    NoteEvent.MISSED -> SignNote(sign, missed = true, missedAt = at, firstTryPass = n?.firstTryPass ?: false)
    NoteEvent.FIRST_TRY_PASS -> SignNote(sign, missed = false, missedAt = null, firstTryPass = true)
    NoteEvent.RIGHT -> n?.copy(missed = false, missedAt = null)
}

/** FR-67: the 'Review my mistakes' set, the newest miss first, at most numbers.json practice.mistakesKept. */
fun mistakeSet(notes: List<SignNote>, n: Numbers): List<SignId> =
    // ISO times in UTC written alike sort as text; the sort is stable, so a tie keeps list order.
    notes.filter { it.missed }.sortedByDescending { it.missedAt ?: "" }.take(n.practice.mistakesKept).map { it.sign }
