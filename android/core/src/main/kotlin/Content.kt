package ph.fslquest.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// The content as loaded from shared/content/ (field names follow shared/content/schemas/).
enum class BuildKind { DEV, STUDY, NORMAL }

@Serializable
data class Localized(val en: String, val fil: String, val ceb: String) {
    operator fun get(code: String): String = when (code) {
        "en" -> en
        "fil" -> fil
        "ceb" -> ceb
        else -> throw IllegalArgumentException("no language $code")
    }
}

@Serializable
enum class SignKind {
    @SerialName("still-letter") STILL_LETTER,
    @SerialName("moving-letter") MOVING_LETTER,
    @SerialName("word") WORD,
}

@Serializable
data class Media(val video: String? = null, val photo: String? = null, val quizPhoto: String? = null)

/** howTo is exactly three lines, each in the three languages (sign.schema.json). */
@Serializable
data class Sign(
    val id: SignId,
    val kind: SignKind,
    val meaning: Localized,
    val howTo: List<Localized>,
    val mistake: Localized,
    val also: Localized? = null,
    val tip: Localized? = null,
    val media: Media? = null,
    val draft: Boolean = false,
)

@Serializable
data class Intro(val note: Localized)

@Serializable
data class Lesson(val id: LessonId, val topic: TopicId, val name: Localized, val signs: List<SignId>, val intro: Intro? = null)

@Serializable
data class ChallengeRef(val id: ChallengeId)

@Serializable
data class Topic(val id: TopicId, val card: CardId, val name: Localized, val lessons: List<LessonId>, val challenge: ChallengeRef)

@Serializable
data class FinalQuestRef(val id: FinalQuestId)

@Serializable
data class Card(val id: CardId, val name: Localized, val covers: Localized, val topics: List<TopicId>, val finalQuest: FinalQuestRef)

@Serializable
enum class CameraState {
    @SerialName("draft") DRAFT,
    @SerialName("passed") PASSED,
}

@Serializable
data class CameraEntry(val sign: SignId, val state: CameraState, val test: JsonObject? = null)

data class Content(
    val version: Int,
    val signs: Map<SignId, Sign>,
    val lessons: Map<LessonId, Lesson>,
    val topics: Map<TopicId, Topic>,
    val cards: Map<CardId, Card>,
    val camera: List<CameraEntry>,
)

/** The signs this build checks with the camera: a passed entry always, a draft one only in a dev or study build. */
fun cameraSigns(c: Content, kind: BuildKind): Set<SignId> =
    c.camera.filter { it.state == CameraState.PASSED || kind != BuildKind.NORMAL }.map { it.sign }.toSet()
