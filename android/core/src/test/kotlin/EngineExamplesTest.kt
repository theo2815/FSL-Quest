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
        val p = assemblePlan(
            i.at("activity"), i.at("id"), i.at("intro"), i.at("signs"), i.at("quizItems"), i.at<List<SignId>>("camera").toSet(),
            kinds = i["kinds"]?.let { read.decodeFromJsonElement<Map<String, SignKind>>(it) }?.mapKeys { SignId(it.key) },
            rng = i["randoms"]?.let { replayRng(read.decodeFromJsonElement(it)) },
            maxCamera = i["maxCamera"]?.let { read.decodeFromJsonElement<Int>(it) },
        )
        put("plan", Json.encodeToJsonElement(p))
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
                "not-passed" -> RunEvent.NotPassed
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
                "bestFlags" to buildJsonObject { val b = bestOf(p, s, n); put("completed", b.completed); put("quizPassed", b.quizPassed); put("signCheckPassed", b.signCheckPassed) },
            )
        )
    }
}

/** The rules of S2-11b and the camera rules of S3-22, as the runner calls them; RulesExamplesTest adds them to its map. */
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
    "engine-camera" to { i -> engine(i, n) },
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

    @Test
    fun `every engine camera example passes`() = assertEquals(emptyList<String>(), examples("engine-camera"))

    private fun sign(ch: Any) = SignId("sign-$ch")
    private fun camera(vararg ch: String) = Step.Camera(ch.map { sign(it) })
    private fun playAll(plan: Plan, vararg evs: RunEvent) = playRun(plan, startRun(plan, t()), evs.map { it to t() }, noBest, n).first

    /** The camera steps' signs, one list per step. */
    private fun cameraOf(p: Plan) = p.steps.filterIsInstance<Step.Camera>().map { it.signs }

    @Test
    fun `FR-44 a Final Quest camera item ends not passed after 3 misses and the run moves on`() {
        val s = playAll(Plan("final-1", Activity.FINAL, listOf(camera("a"), camera("b"))), RunEvent.Answer(false), RunEvent.Answer(false), RunEvent.Answer(false), RunEvent.NotPassed)
        assertEquals(1, s.index)
        assertEquals(Phase.CAMERA, s.phase)
        assertEquals(0, s.tries)
        assertEquals(listOf(AnswerMark(0, right = false, notPassed = true)), s.answers)
    }

    @Test
    fun `a not-passed event on a lesson camera step changes nothing`() {
        val s = playAll(Plan("lesson-1", Activity.LESSON, listOf(camera("a"), camera("b"))), RunEvent.NotPassed)
        assertEquals(0, s.index)
        assertEquals(emptyList<AnswerMark>(), s.answers)
    }

    @Test
    fun `a camera row asks its signs in order and a right answer moves to the next sign with 0 tries`() {
        val row = Plan("challenge-1", Activity.CHALLENGE, listOf(camera("a", "b", "c")))
        val two = playAll(row, RunEvent.Answer(true), RunEvent.Answer(false), RunEvent.Answer(false), RunEvent.Answer(true))
        assertEquals(0, two.index)
        assertEquals(0, two.tries)
        assertEquals(listOf(AnswerMark(0, right = true, sign = sign("a")), AnswerMark(0, right = true, sign = sign("b"))), two.answers)
        val waiting = advance(row, two, RunEvent.Next, t())
        assertEquals(0, waiting.index) // sign c is still open
        assertEquals(1, advance(row, advance(row, waiting, RunEvent.Answer(true), t()), RunEvent.Next, t()).index)
    }

    @Test
    fun `F-423 FR-53 assemblePlan orders camera steps still letters then moving letters then words and samples via rng before the sort`() {
        val kinds = listOf("a", "b", "c", "d").associate { sign(it) to SignKind.STILL_LETTER } + mapOf(sign("j") to SignKind.MOVING_LETTER, sign("hello") to SignKind.WORD)
        val four = listOf("j", "a", "hello", "b").map { sign(it) }
        fun ordered(kinds: Map<SignId, SignKind>?) = cameraOf(assemblePlan(Activity.LESSON, "l1", false, four, emptyList(), four.toSet(), kinds = kinds)).flatten()
        assertEquals(listOf("a", "b", "j", "hello").map { sign(it) }, ordered(kinds))
        assertEquals(four, ordered(null))

        val six = listOf("j", "a", "b", "c", "d", "hello").map { sign(it) }
        val challenge = assemblePlan(Activity.CHALLENGE, "challenge-1", false, six, emptyList(), six.toSet(), kinds = kinds, rng = replayRng(listOf(5, 2, 0)))
        assertEquals(camera("b", "j", "hello"), challenge.steps.last())

        val c = alphabetContent()
        val final = assemblePlan(
            Activity.FINAL, "final-26", false, c.signs.keys.toList(), emptyList(), c.signs.keys,
            kinds = c.signs.mapValues { it.value.kind }, rng = replayRng(listOf(25, 9, 0, 1, 2)), maxCamera = n.quizSize.finalQuestCamera,
        )
        assertEquals(5, cameraOf(final).size)
        assertEquals(listOf(camera("z"), camera("j")), final.steps.takeLast(2))
    }

    /** One card of one lesson with the 26 letters; j and z move. */
    private fun alphabetContent(): Content {
        val letters = ('a'..'z').map { ch ->
            Sign(sign(ch), if (ch == 'j' || ch == 'z') SignKind.MOVING_LETTER else SignKind.STILL_LETTER, name, List(3) { name }, name, draft = true)
        }
        return Content(
            version = 1,
            signs = letters.associateBy { it.id },
            lessons = mapOf(LessonId("lesson-26") to Lesson(LessonId("lesson-26"), TopicId("topic-26"), name, letters.map { it.id })),
            topics = mapOf(TopicId("topic-26") to Topic(TopicId("topic-26"), CardId("card-26"), name, listOf(LessonId("lesson-26")), ChallengeRef(ChallengeId("challenge-26")))),
            cards = mapOf(CardId("card-26") to Card(CardId("card-26"), name, name, listOf(TopicId("topic-26")), FinalQuestRef(FinalQuestId("final-26")))),
            camera = emptyList(),
        )
    }

    @Test
    fun `FR-128 FR-38 F-423 buildPlan for Final Quest builds 15 quiz plus 5 camera steps`() {
        val c = alphabetContent()
        fun final(camera: Set<SignId>) = buildPlan(Activity.FINAL, "final-26", c, n, camera, replayRng(listOf(3, 1, 4, 1, 5, 9, 2, 6)))
        fun quizOf(p: Plan) = p.steps.filterIsInstance<Step.Quiz>().map { it.item.kind }
        val all = final(c.signs.keys)
        assertEquals(12, quizOf(all).count { it == QuizKind.WATCH_PICK })
        assertEquals(3, quizOf(all).count { it == QuizKind.MATCH })
        assertEquals(5, cameraOf(all).size)
        assertEquals(20, all.steps.size)
        assertFalse(finalQuestPassed(15, all.steps.size, n)) // FR-38: a full quiz with every camera item skipped is 75%
        val one = final(setOf(sign("a")))
        assertEquals(19 to 1, quizOf(one).size to cameraOf(one).size)
        assertEquals(20, final(emptySet()).steps.size)
        assertEquals(15, buildPlan(Activity.FINAL, "final-1", content, n, emptySet(), counting).steps.size)
    }

    @Test
    fun `F-426 runResult passed agrees with bestOf on Final Quest`() {
        val letters = ('a'..'o').map { sign(it) }
        val quiz = letters.mapIndexed { k, s -> Step.Quiz(QuizItem("q$k", QuizKind.WATCH_PICK, s, listOf(s, sign("x"), sign("y")))) }
        val plan = Plan("fq1", Activity.FINAL, quiz + letters.take(5).map { Step.Camera(listOf(it)) }, gateAfter = 14)
        val events = buildList {
            for (k in letters.indices) { add(RunEvent.Answer(k < 11)); add(RunEvent.Next) }
            add(RunEvent.Next) // from the quiz result to the camera part
            repeat(5) { add(RunEvent.Answer(true)); add(RunEvent.Next) }
        }
        val s = playAll(plan, *events.toTypedArray())
        assertEquals(Phase.DONE, s.phase)
        assertTrue(bestOf(plan, s, n).completed) // 11 + 5 of 20
        assertTrue(runResult(plan, s, n).passed)
    }

    @Test
    fun `FR-134 a camera-only plan keeps Activity LESSON and never passes the quiz`() {
        val abc = listOf("a", "b", "c").map { sign(it) }
        val quizItems = buildQuiz(QuizInput("quick", signs, emptyList(), emptyList()), n, counting)
        assertEquals(5, quizItems.size)
        assertEquals(
            Plan("l1", Activity.LESSON, listOf(camera("a"), camera("c"))),
            assemblePlan(Activity.LESSON, "l1", true, abc, quizItems, setOf(sign("a"), sign("c")), cameraOnly = true),
        )
        val plan = buildPlan(Activity.LESSON, "lesson-1", content, n, setOf(sign("b"), sign("d")), counting, cameraOnly = true)
        assertEquals(listOf(camera("b"), camera("d")), plan.steps)
        assertEquals(null, plan.gateAfter)
        val s = playAll(plan, RunEvent.Answer(true), RunEvent.Next, RunEvent.Answer(true), RunEvent.Next)
        assertEquals(Phase.DONE, s.phase)
        assertFalse(runResult(plan, s, n).passed)
        assertEquals(
            Best(quiz = 0, stars = 0, points = 2 * n.points.cameraItem, completed = false, quizPassed = false, signCheckPassed = true, passedAt = null),
            bestOf(plan, s, n),
        )
    }
}
