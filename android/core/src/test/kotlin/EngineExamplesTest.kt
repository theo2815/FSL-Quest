package ph.fslquest.core

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.AnswerMark
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.assemblePlan
import ph.fslquest.core.engine.bestOf
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.isSaved
import ph.fslquest.core.engine.latestRun
import ph.fslquest.core.engine.policyFor
import ph.fslquest.core.engine.resumeRun
import ph.fslquest.core.engine.runResult
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.mergeBest

// The adapters of quiz-build, sign-notes and engine (the website's testkit.ts registry), and the engine's own tests.
private val read = Json { ignoreUnknownKeys = true } // an example's input holds keys a function does not read
private val out = Json { encodeDefaults = true } // Best: a null passedAt is written, as the examples write it
private inline fun <reified T> JsonObject.at(key: String): T = read.decodeFromJsonElement(getValue(key))

private val noBest = Best(quiz = 0, stars = 0, points = 0, completed = false, quizPassed = false, signCheckPassed = false, passedAt = null)

/** The examples' Rng (quiz-build.json about line): the numbers in order, from the first again when used up, each modulo max. */
fun replayRng(randoms: List<Int>): Rng = object : Rng {
    private var next = 0
    override fun int(maxExclusive: Int) = if (randoms.isEmpty()) 0 else randoms[next++ % randoms.size] % maxExclusive
}

/** Plays events the way the lesson holder does: next settles the quiz when settleQuiz takes it, then merges the best. */
fun playRun(p: Plan, start: RunState, events: List<Pair<RunEvent, String>>, before: Best, n: Numbers): Pair<RunState, Best> {
    var s = start
    var best = before
    for ((ev, at) in events) {
        val settled = if (ev == RunEvent.Next) settleQuiz(p, s, best, n, at) else s
        if (settled !== s) best = mergeBest(best, bestOf(p, settled, n))
        s = if (settled !== s) settled else advance(p, s, ev, at)
    }
    return s to best
}

@Serializable private data class RowPlan(val activity: Activity)
@Serializable private data class Row(val planId: String, val savedAt: String, val plan: RowPlan)

private fun engine(i: JsonObject, n: Numbers): JsonObject = when (i.at<String>("op")) {
    "plan" -> buildJsonObject {
        put("plan", Json.encodeToJsonElement(assemblePlan(i.at("activity"), i.at("id"), i.at("intro"), i.at("signs"), i.at("quizItems"), i.at<List<SignId>>("camera").toSet())))
    }
    "policy" -> Json.encodeToJsonElement(policyFor(i.at("activity"), n)).jsonObject
    "latest" -> buildJsonObject {
        val runs = i.at<List<Row>>("runs").map { SavedRun(Plan(it.planId, it.plan.activity, emptyList()), RunState(1, 0, Phase.LEARN, emptyList(), 0, 0, it.savedAt)) }
        put("planId", latestRun(runs)?.plan?.id)
    }
    else -> {
        val saved = i["saved"]?.let { read.decodeFromJsonElement<SavedRun>(it) }
        val p = saved?.plan ?: i.at("plan")
        val now = i.at<String>("now")
        val events = i.getValue("events").jsonArray.map { it.jsonObject }.map { e ->
            val ev = when (val t = e.at<String>("t")) {
                "next" -> RunEvent.Next
                "back" -> RunEvent.Back
                "skip" -> RunEvent.Skip
                "answer" -> RunEvent.Answer(e.at("right"))
                else -> error("unknown event $t")
            }
            ev to e.at<String>("at")
        }
        val (s, best) = playRun(p, if (saved != null) resumeRun(p, saved.state, now) else startRun(p, now), events, i["best"]?.let { read.decodeFromJsonElement<Best>(it) } ?: noBest, n)
        JsonObject(
            Json.encodeToJsonElement(s).jsonObject + mapOf(
                "runResult" to Json.encodeToJsonElement(runResult(p, s, n)),
                "plan" to Json.encodeToJsonElement(p),
                "best" to out.encodeToJsonElement(best),
            )
        )
    }
}

/** The three rules of S2-11b, as the runner calls them; RulesExamplesTest adds them to its map. */
internal fun engineRules(n: Numbers): Map<String, RuleFn> = mapOf(
    "quiz-build" to { i ->
        val items = buildQuiz(read.decodeFromJsonElement(i), n, replayRng(i.at("randoms")))
        buildJsonObject { put("items", JsonArray(items.map { JsonObject(Json.encodeToJsonElement(it).jsonObject - "id") })) }
    },
    "sign-notes" to { i ->
        val notes = i.at<List<SignNote>>("notes")
        val e = i["event"]?.jsonObject
        if (e == null) {
            buildJsonObject { put("mistakes", Json.encodeToJsonElement(mistakeSet(notes, n))) }
        } else {
            val sign = e.at<SignId>("sign")
            val note = applyNote(notes.find { it.sign == sign }, sign, e.at("ev"), e.at("at"))
            val rest = notes.mapNotNull { if (it.sign == sign) note else it }
            buildJsonObject { put("notes", Json.encodeToJsonElement(if (note != null && notes.none { it.sign == sign }) rest + note else rest)) }
        }
    },
    "engine" to { i -> engine(i, n) },
)

class EngineExamplesTest {
    private val rules = File("../../shared/rules")
    private fun file(name: String): JsonObject? = File(rules, name).takeIf { it.isFile }?.let { Json.parseToJsonElement(it.readText()).jsonObject }
    private val index = file("index.json")!!
    private val n = Json.decodeFromString<Numbers>(File(rules, "numbers.json").readText())

    /** The runner on the real index with only this rule listed, so a missing android listing fails as "nothing ran". */
    private fun examples(id: String): List<String> {
        val only = JsonObject(index + ("rules" to JsonArray(index.getValue("rules").jsonArray.filter { it.jsonObject.getValue("id").jsonPrimitive.content == id })))
        return runRules(only, ::file, mapOf(id to engineRules(n).getValue(id)))
    }

    // Lesson 1 of a stand-in card: an intro and the signs a to e; its Challenge and Final Quest ask the same five.
    private val signs = listOf("a", "b", "c", "d", "e").map { SignId("sign-$it") }
    private val name = Localized("x", "x", "x")
    private val content = Content(
        version = 1,
        signs = emptyMap(),
        lessons = mapOf(LessonId("lesson-1") to Lesson(LessonId("lesson-1"), TopicId("topic-1"), name, signs, Intro(name))),
        topics = mapOf(TopicId("topic-1") to Topic(TopicId("topic-1"), CardId("card-1"), name, listOf(LessonId("lesson-1")), ChallengeRef(ChallengeId("challenge-1")))),
        cards = mapOf(CardId("card-1") to Card(CardId("card-1"), name, name, listOf(TopicId("topic-1")), FinalQuestRef(FinalQuestId("final-1")))),
        camera = emptyList(),
    )
    private val counting = object : Rng {
        private var k = 0
        override fun int(maxExclusive: Int) = k++ % maxExclusive
    }
    private val lesson = buildPlan(Activity.LESSON, "lesson-1", content, n, emptySet(), counting)
    private var minute = 0
    private fun t() = "2026-12-06T09:%02d:00Z".format(minute++)
    private fun play(s: RunState, vararg evs: RunEvent, before: Best = noBest) = playRun(lesson, s, evs.map { it to t() }, before, n)
    private val toQuiz = Array<RunEvent>(6) { RunEvent.Next } // the note and five sign cards

    /** Answers the five quiz steps. The Match board (step 10) ends when its three pairs are matched; a wrong board misses one first. */
    private fun quiz(right: List<Boolean>): Array<RunEvent> = buildList {
        for (k in 0 until 4) { add(RunEvent.Answer(right[k])); add(RunEvent.Next) }
        if (!right[4]) add(RunEvent.Answer(false))
        repeat(3) { add(RunEvent.Answer(true)) }
    }.toTypedArray()

    @Test
    fun `every quiz build example passes`() = assertEquals(emptyList<String>(), examples("quiz-build"))

    @Test
    fun `every sign note example passes`() = assertEquals(emptyList<String>(), examples("sign-notes"))

    @Test
    fun `every engine example passes`() = assertEquals(emptyList<String>(), examples("engine"))

    @Test
    fun `a match board is one question right only when every pair is right first time`() {
        assertTrue(matchRight(listOf(true, true, true)))
        assertFalse(matchRight(listOf(true, false, true)))
        assertFalse(matchRight(emptyList()))
        assertEquals(listOf(10), lesson.steps.withIndex().filter { (it.value as? Step.Quiz)?.item?.kind == QuizKind.MATCH }.map { it.index })
        val (clean, _) = play(startRun(lesson, t()), *toQuiz, *quiz(List(5) { true }))
        assertEquals(AnswerMark(10, true), clean.answers.last())
        val (missed, _) = play(startRun(lesson, t()), *toQuiz, *quiz(listOf(true, true, true, true, false)))
        assertEquals(AnswerMark(10, false), missed.answers.last())
        assertEquals(5, runResult(lesson, missed, n).total) // the board is one of five questions
    }

    @Test
    fun `buildPlan practice uses the given signs and keeps their order`() {
        val p = buildPlan(Activity.PRACTICE, "mistakes", content, n, emptySet(), replayRng(listOf(3, 1, 4)), listOf("d", "a", "gone", "c").map { SignId("sign-$it") })
        // One question per sign the content has, in the order given; a sign it no longer has is left out (rule 7).
        assertEquals(listOf("d", "a", "c").map { SignId("sign-$it") }, p.steps.map { (it as Step.Quiz).item.sign })
        assertEquals(Triple("mistakes", Activity.PRACTICE, 2), Triple(p.id, p.activity, p.gateAfter))
        assertTrue(p.steps.all { val q = (it as Step.Quiz).item; q.kind == QuizKind.WATCH_PICK && q.sign in q.options && q.options.size == n.quizBuild.watchPickOptions })
    }

    @Test
    fun `a sign may repeat when the topic is short`() {
        val challenge = buildPlan(Activity.CHALLENGE, "challenge-1", content, n, emptySet(), counting)
        val asked = challenge.steps.map { (it as Step.Quiz).item.sign }
        assertEquals(n.quizSize.challenge.min, asked.size) // 5 signs, clamped up to 8 questions
        assertTrue(asked.toString(), asked.size > asked.toSet().size)
        assertEquals(asked.size - 1, challenge.gateAfter)
    }

    @Test
    fun `failing the gate retries the quiz only`() {
        val (failed, _) = play(startRun(lesson, t()), *toQuiz, *quiz(listOf(true, true, false, false, false)), RunEvent.Next)
        assertEquals(Phase.RESULT, failed.phase)
        assertEquals(false, failed.result?.passed)
        val (again, _) = play(failed, RunEvent.Next)
        assertEquals(6, again.index) // the first quiz step, not the note or a sign card
        assertEquals(Phase.QUIZ, again.phase)
        assertEquals(emptyList<AnswerMark>(), again.answers)
        val (back, _) = play(failed, RunEvent.Back)
        assertEquals(1, back.index) // Back from a failed gate: the first sign card
    }

    @Test
    fun `a resume at a later time keeps the step`() {
        val (s, _) = play(startRun(lesson, t()), *toQuiz, RunEvent.Answer(true), RunEvent.Next, RunEvent.Answer(false))
        val resumed = resumeRun(lesson, s, "2026-12-07T08:00:00Z")
        assertEquals(s.copy(savedAt = "2026-12-07T08:00:00Z"), resumed)
        assertEquals(7, resumed.index)
        assertEquals(startRun(lesson, "2026-12-07T08:00:00Z"), resumeRun(lesson, s.copy(v = 2), "2026-12-07T08:00:00Z"))
    }

    @Test
    fun `a practice run is not saved`() {
        assertFalse(isSaved(Activity.PRACTICE))
        assertTrue(listOf(Activity.LESSON, Activity.CHALLENGE, Activity.FINAL).all { isSaved(it) })
        assertFalse(policyFor(Activity.PRACTICE, n).saved)
        val run = startRun(lesson, "2026-12-06T09:00:00Z")
        val practice = SavedRun(lesson.copy(id = "practice", activity = Activity.PRACTICE), run.copy(savedAt = "2026-12-06T10:00:00Z"))
        assertEquals("lesson-1", latestRun(listOf(SavedRun(lesson, run), practice))?.plan?.id)
    }

    @Test
    fun `the merge outcome is kept once in the saved state`() {
        val (atGate, _) = play(startRun(lesson, t()), *toQuiz, *quiz(List(5) { true }))
        val settled = settleQuiz(lesson, atGate, noBest, n, t())
        val outcome = settled.result!! // a passed quiz keeps what the run added
        assertEquals(50, outcome.pointsAdded)
        assertSame(settled, settleQuiz(lesson, settled, bestOf(lesson, settled, n), n, t())) // a second settle changes nothing
        // The saved row keeps the plan as built and the outcome, so a killed app rebuilds the summary.
        val row = SavedRun(lesson, settled)
        val back = Json.decodeFromString<SavedRun>(Json.encodeToString(row))
        assertEquals(row, back)
        assertEquals(outcome, back.state.result)
    }

    @Test
    fun `numbers file still fits the numbers type`() {
        val raw = Json.parseToJsonElement(File(rules, "numbers.json").readText()).jsonObject
        fun num(path: String) = path.split('.').fold<String, kotlinx.serialization.json.JsonElement>(raw) { o, k -> o.jsonObject.getValue(k) }.jsonPrimitive.int
        val quiz = mapOf(
            "quizSize.quick" to n.quizSize.quick,
            "quizSize.challenge.min" to n.quizSize.challenge.min,
            "quizSize.challenge.max" to n.quizSize.challenge.max,
            "quizSize.finalQuest.min" to n.quizSize.finalQuest.min,
            "quizSize.finalQuest.max" to n.quizSize.finalQuest.max,
            "quizBuild.watchPickOptions" to n.quizBuild.watchPickOptions,
            "quizBuild.matchPairs" to n.quizBuild.matchPairs,
            "quizBuild.matchOneIn" to n.quizBuild.matchOneIn,
            "practice.setSize" to n.practice.setSize,
            "practice.mistakesKept" to n.practice.mistakesKept,
        )
        for ((path, v) in quiz) assertEquals(path, num(path), v)
    }
}
