package ph.fslquest.core.engine

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import ph.fslquest.core.Card
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.Numbers
import ph.fslquest.core.QuizInput
import ph.fslquest.core.QuizItem
import ph.fslquest.core.Rng
import ph.fslquest.core.SignId
import ph.fslquest.core.Topic
import ph.fslquest.core.buildQuiz

/** A note step carries no text: the screen reads the lesson's intro from content. A quiz step holds its QuizItem. */
@Serializable(with = StepSerializer::class)
sealed interface Step {
    data object Note : Step
    data class Sign(val sign: SignId) : Step
    data class Quiz(val item: QuizItem) : Step
    data class Camera(val signs: List<SignId>) : Step
}

/**
 * A step is saved as the website saves it: { kind, ... }, a quiz step being its QuizItem as it is (kind watch-pick or
 * match). A generated sealed serializer cannot do this, as QuizItem has its own kind field.
 */
object StepSerializer : KSerializer<Step> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ph.fslquest.core.engine.Step")

    override fun serialize(encoder: Encoder, value: Step) {
        val json = (encoder as JsonEncoder).json
        encoder.encodeJsonElement(
            when (value) {
                Step.Note -> buildJsonObject { put("kind", "note") }
                is Step.Sign -> buildJsonObject { put("kind", "sign"); put("sign", value.sign.v) }
                is Step.Quiz -> json.encodeToJsonElement(value.item)
                is Step.Camera -> buildJsonObject { put("kind", "camera"); put("signs", json.encodeToJsonElement(value.signs)) }
            }
        )
    }

    override fun deserialize(decoder: Decoder): Step {
        val json = (decoder as JsonDecoder).json
        val o = decoder.decodeJsonElement().jsonObject
        return when (o["kind"]?.jsonPrimitive?.content) {
            "note" -> Step.Note
            "sign" -> Step.Sign(json.decodeFromJsonElement(o.getValue("sign")))
            "camera" -> Step.Camera(json.decodeFromJsonElement(o.getValue("signs")))
            else -> Step.Quiz(json.decodeFromJsonElement(o)) // watch-pick or match; any other kind fails in QuizItem's decoder
        }
    }
}

@Serializable
enum class Activity {
    @SerialName("lesson") LESSON,
    @SerialName("challenge") CHALLENGE,
    @SerialName("final") FINAL,
    @SerialName("practice") PRACTICE,
    @SerialName("exam") EXAM,
    @SerialName("redo") REDO,
}

/** id is the lesson's, Challenge's or Final Quest's own ID, so a replay finds its saved run. gateAfter: the last quiz step. */
@Serializable
data class Plan(val id: String, val activity: Activity, val steps: List<Step>, val gateAfter: Int? = null)

/**
 * FR-26, FR-34, FR-48: a lesson is its note (when it has an intro), one card per sign, the quiz, then the camera steps;
 * a Challenge and a Final Quest start at the quiz. A sign has a camera step only when it is on the camera list handed in,
 * so an empty list gives no camera step. A Challenge's camera step is one row item of its first 3 camera signs, and none
 * with fewer than 2 (FR-34).
 */
fun assemblePlan(activity: Activity, id: String, intro: Boolean, signs: List<SignId>, quizItems: List<QuizItem>, camera: Set<SignId>): Plan {
    val learn: List<Step> = if (activity != Activity.LESSON) emptyList() else listOfNotNull(Step.Note.takeIf { intro }) + signs.map { Step.Sign(it) }
    val onCamera = signs.filter { it in camera }
    val cameraSteps = when {
        activity != Activity.CHALLENGE -> onCamera.map { Step.Camera(listOf(it)) }
        onCamera.size >= 2 -> listOf(Step.Camera(onCamera.take(3)))
        else -> emptyList()
    }
    val steps = learn + quizItems.map { Step.Quiz(it) } + cameraSteps
    return Plan(id, activity, steps, if (quizItems.isEmpty()) null else learn.size + quizItems.size - 1)
}

/**
 * The plan of a lesson, Challenge or Final Quest from its ID. It is saved with the run, so a resume never builds it again.
 * A practice set (FR-66 to FR-68) is one Watch and Pick question per sign of [signs], in that order; its id is its kind.
 */
fun buildPlan(activity: Activity, id: String, c: Content, n: Numbers, camera: Set<SignId>, rng: Rng, signs: List<SignId>? = null): Plan {
    fun lessonSigns(l: LessonId) = c.lessons[l]?.signs.orEmpty()
    fun topicSigns(t: Topic?) = t?.lessons.orEmpty().flatMap { lessonSigns(it) }.distinct()
    fun cardSigns(card: Card) = card.topics.flatMap { topicSigns(c.topics[it]) }.distinct()
    if (activity == Activity.PRACTICE) {
        fun topicOf(s: SignId) = c.lessons.values.find { s in it.signs }?.let { c.topics[it.topic] }
        val known = signs.orEmpty().filter { s -> topicOf(s)?.let { it.card in c.cards } == true } // a sign the content no longer has is left out
        // buildQuiz's own question for one sign alone (a quiz of 1, no Match board): the other options from its topic and card.
        val one = n.copy(quizSize = n.quizSize.copy(quick = 1), quizBuild = n.quizBuild.copy(matchOneIn = Int.MAX_VALUE))
        val quizItems = known.flatMapIndexed { q, sign ->
            val tp = topicOf(sign)!!
            buildQuiz(QuizInput("quick", listOf(sign), topicSigns(tp), cardSigns(c.cards.getValue(tp.card))), one, rng).map { it.copy(id = "q${q + 1}") }
        }
        return assemblePlan(activity, id, false, known, quizItems, camera)
    }
    val lesson = if (activity == Activity.LESSON) c.lessons[LessonId(id)] else null
    val topic = when {
        lesson != null -> c.topics[lesson.topic]
        activity == Activity.CHALLENGE -> c.topics.values.find { it.challenge.id.v == id }
        else -> null
    }
    val card = when {
        topic != null -> c.cards[topic.card]
        activity == Activity.FINAL -> c.cards.values.find { it.finalQuest.id.v == id }
        else -> null
    }
    require(card != null && (activity == Activity.FINAL || topic != null) && (activity != Activity.LESSON || lesson != null)) { "buildPlan: no $activity $id" }
    val quizActivity = when (activity) {
        Activity.LESSON -> "quick"
        Activity.CHALLENGE -> "challenge"
        else -> "final"
    }
    val quiz = QuizInput(quizActivity, lesson?.signs.orEmpty(), topicSigns(topic), cardSigns(card))
    val asked = when (activity) {
        Activity.LESSON -> quiz.lesson
        Activity.CHALLENGE -> quiz.topic
        else -> quiz.card
    }
    return assemblePlan(activity, id, lesson?.intro != null, asked, buildQuiz(quiz, n, rng), camera)
}
