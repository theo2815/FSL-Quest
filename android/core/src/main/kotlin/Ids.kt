package ph.fslquest.core

import kotlinx.serialization.Serializable

// Content and app IDs. An ID is never reused; a stored row whose ID no longer exists is ignored.
@Serializable @JvmInline value class SignId(val v: String)
@Serializable @JvmInline value class LessonId(val v: String)
@Serializable @JvmInline value class TopicId(val v: String)
@Serializable @JvmInline value class ChallengeId(val v: String)
@Serializable @JvmInline value class FinalQuestId(val v: String)
@Serializable @JvmInline value class CardId(val v: String)
@Serializable @JvmInline value class BadgeId(val v: String)
