package ph.fslquest.core

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.PointsFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.gateOpen
import ph.fslquest.core.rules.lessonStatus
import ph.fslquest.core.rules.mergeBest
import ph.fslquest.core.rules.pointsFor
import ph.fslquest.core.rules.starsFor

/** A rule as the runner calls it: an example's input in, the shape of its expect out. */
typealias RuleFn = (JsonObject) -> JsonElement

/**
 * Runs every example of every rule index.json lists for android (NFR-52; the website's twin is testkit.ts runExamples).
 * examplesOf gives a rule file by its name. Gives the problems found; empty means pass.
 */
fun runRules(index: JsonObject, examplesOf: (String) -> JsonObject?, functions: Map<String, RuleFn>): List<String> {
    val problems = mutableListOf<String>()
    var ran = 0
    val listed = index.getValue("rules").jsonArray.map { it.jsonObject }
        .filter { r -> r.getValue("apps").jsonArray.any { it.jsonPrimitive.content == "android" } }
    for (id in functions.keys - listed.map { it.str("id") }.toSet()) problems += "$id: unknown rule id (not listed for android)"
    for (r in listed) {
        val id = r.str("id")
        val file = examplesOf(r.str("file"))
        val examples = file?.get("examples")?.jsonArray.orEmpty().map { it.jsonObject }
        val fn = functions[id]
        when {
            file != null && file.str("rule") != id -> problems += "$id: ${r.str("file")} says its rule is ${file.str("rule")}"
            examples.isEmpty() -> problems += "$id: no examples"
            fn == null -> problems += "$id: listed for android but has no function"
            else -> for (e in examples) {
                val got = compared(id, fn(e.getValue("input").jsonObject), e["expect"])
                ran++
                if (got != e["expect"]) problems += "$id: ${e.str("name")}: gave $got, expected ${e["expect"]}"
            }
        }
    }
    if (ran == 0) problems += "nothing ran"
    return problems
}

private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content

/** engine.json, engine-camera.json and practice-sets.json compare only the keys their expect lists (their about lines); every other rule
 * compares the whole answer. */
fun compared(id: String, got: JsonElement, expect: JsonElement?): JsonElement =
    if ((id == "engine" || id == "engine-camera" || id == "practice-sets") && got is JsonObject && expect is JsonObject) JsonObject(got.filterKeys { it in expect }) else got

/** The shared rule examples both apps pass (shared/rules/index.json). */
class RulesExamplesTest {
    private val rules = File("../../shared/rules")
    private fun file(name: String): JsonObject? = File(rules, name).takeIf { it.isFile }?.let { Json.parseToJsonElement(it.readText()).jsonObject }
    private val index = file("index.json")!!
    private val n = Json.decodeFromString<Numbers>(File(rules, index.str("numbers")).readText())
    private val out = Json { encodeDefaults = true } // a null passedAt is written, as the examples write it

    @Serializable
    private data class Quiz(val correct: Int, val total: Int)

    @Serializable
    private data class TriesInput(val activity: Activity, val misses: Int, val canSee: Boolean)

    private val lenient = Json { ignoreUnknownKeys = true } // a badges.json best entry holds both a Best and its info

    private val functions: Map<String, RuleFn> = mapOf<String, RuleFn>(
        "stars" to { i -> Json.decodeFromJsonElement<Quiz>(i).let { q -> buildJsonObject { put("stars", starsFor(q.correct, q.total, n)) } } },
        "quiz-gate" to { i -> Json.decodeFromJsonElement<Quiz>(i).let { q -> buildJsonObject { put("open", gateOpen(q.correct, q.total, n)) } } },
        "lesson-status" to { i -> buildJsonObject { put("status", out.encodeToJsonElement(lessonStatus(Json.decodeFromJsonElement<LessonFacts>(i)))) } },
        "points" to { i -> buildJsonObject { put("points", pointsFor(Json.decodeFromJsonElement<PointsFacts>(i), n)) } },
        "best-merge" to { i ->
            val a = Json.decodeFromJsonElement<Best>(i.getValue("a"))
            val b = Json.decodeFromJsonElement<Best>(i.getValue("b"))
            buildJsonObject { put("best", out.encodeToJsonElement(mergeBest(a, b))) }
        },
        // The examples name a step list or a card: unlock.json's two shapes, as the website's testkit reads them.
        "unlock" to { i ->
            val best = Json.decodeFromJsonElement<Map<String, Best>>(i.getValue("best"))
            val ask = i.str("ask")
            val open = i["steps"]?.let { unlockedStep(Json.decodeFromJsonElement<List<Stop>>(it), best, ask) }
                ?: unlockedCard(Json.decodeFromJsonElement<List<String>>(i.getValue("alphabetLessons")), best, CardId(ask), n)
            buildJsonObject { put("open", open) }
        },
        "percent" to { i -> buildJsonObject { put("percent", percentOf(Json.decodeFromJsonElement<List<Status>>(i.getValue("steps")))) } },
        "course-status" to { i ->
            val s = courseStatusOf(i.getValue("open").jsonPrimitive.boolean, Json.decodeFromJsonElement<List<CourseStep>>(i.getValue("steps")), i.getValue("finalPassed").jsonPrimitive.boolean)
            buildJsonObject { put("status", out.encodeToJsonElement(s)) }
        },
        "next-step" to { i ->
            nextStepOf(Json.decodeFromJsonElement<List<StepFacts>>(i.getValue("steps")))?.let { out.encodeToJsonElement(it) } ?: buildJsonObject { put("id", JsonNull) }
        },
        "challenge-status" to { i -> buildJsonObject { put("status", out.encodeToJsonElement(challengeStatus(Json.decodeFromJsonElement<LessonFacts>(i)))) } },
        "close-call" to { i -> Json.decodeFromJsonElement<Quiz>(i).let { q -> buildJsonObject { put("close", closeCall(q.correct, q.total, n)) } } },
        "final-quest" to { i -> Json.decodeFromJsonElement<Quiz>(i).let { q -> buildJsonObject { put("passed", finalQuestPassed(q.correct, q.total, n)) } } },
        // Each best entry carries the kind and cameraSigns the stored row never holds: split into the Best and its info.
        "badges" to { i ->
            val rows = i.getValue("best").jsonObject
            val earned = earnedBadges(
                BadgeFacts(
                    best = rows.mapValues { (_, r) -> lenient.decodeFromJsonElement<Best>(r) },
                    info = rows.mapValues { (_, r) -> lenient.decodeFromJsonElement<BadgeInfo>(r) },
                    notes = Json.decodeFromJsonElement<List<SignNote>>(i.getValue("notes")),
                    finalsPassed = Json.decodeFromJsonElement<List<CardId>>(i.getValue("finalsPassed")),
                ),
                n,
            )
            buildJsonObject { put("earned", out.encodeToJsonElement(earned)) }
        },
        "tries" to { i ->
            val t = Json.decodeFromJsonElement<TriesInput>(i)
            buildJsonObject { put("action", out.encodeToJsonElement(triesAction(t.activity, t.misses, t.canSee, n))) }
        },
        // lessons is an ordered map of lesson ID to its signs, in card order, as practiceInput gives it.
        "practice-sets" to { i ->
            val lessons = Json.decodeFromJsonElement<Map<LessonId, List<SignId>>>(i.getValue("lessons"))
            val unlocked = Json.decodeFromJsonElement<List<LessonId>>(i.getValue("unlockedLessons"))
            val best = Json.decodeFromJsonElement<Map<String, Best>>(i.getValue("best"))
            val op = i.str("op")
            if (op == "replay") {
                buildJsonObject { put("lessons", out.encodeToJsonElement(practiceLessons(lessons, unlocked, best))); put("best", out.encodeToJsonElement(best)) }
            } else {
                val kind = PracticeKind.entries.first { it.name.lowercase() == op }
                val notes = Json.decodeFromJsonElement<List<SignNote>>(i.getValue("notes"))
                val rng = replayRng(Json.decodeFromJsonElement<List<Int>>(i.getValue("randoms")))
                buildJsonObject { put("signs", out.encodeToJsonElement(practiceSigns(kind, i["lesson"]?.let { LessonId(it.jsonPrimitive.content) }, lessons, unlocked, notes, n, rng))) }
            }
        },
    ) + engineRules(n)

    // The runner on planted indexes and rule files, never the real ones.
    private fun plant(vararg rules: Pair<String, String>) = buildJsonObject {
        put("version", 1)
        put("numbers", "numbers.json")
        put("rules", buildJsonArray {
            for ((id, app) in rules) add(buildJsonObject {
                put("id", id); put("file", "g.json"); put("fr", buildJsonArray {}); put("apps", buildJsonArray { add(app) })
            })
        })
    }
    private fun gateFile(rule: String = "quiz-gate", examples: Boolean = true) = Json.parseToJsonElement(
        """{"rule": "$rule", "about": "", "examples": [${if (examples) """{"name": "open", "input": {"correct": 3, "total": 5}, "expect": {"open": true}}""" else ""}]}"""
    ).jsonObject

    @Test
    fun `numbers file fits the numbers type`() {
        // Strict Json: a key the type lacks fails, and so does a key the file lacks.
        val text = File(rules, "numbers.json").readText()
        assertEquals(Json.parseToJsonElement(text), Json.encodeToJsonElement(Json.decodeFromString<Numbers>(text)))
    }

    @Test
    fun `every listed rule has examples`() {
        val listed = index.getValue("rules").jsonArray.map { it.jsonObject }
        assertTrue(listed.isNotEmpty())
        for (r in listed) assertFalse(r.str("id"), file(r.str("file"))?.get("examples")?.jsonArray.isNullOrEmpty())
    }

    @Test
    fun `FR-57 NFR-52 every android rule example passes`() {
        assertEquals(emptyList<String>(), runRules(index, ::file, functions))
    }

    @Test
    fun `the runner fails on an unknown rule id`() {
        val problems = runRules(plant("quiz-gate" to "android"), { gateFile() }, functions)
        assertTrue(problems.toString(), problems.any { it.startsWith("stars: unknown rule id") })
        val renamed = runRules(plant("quiz-gate" to "android"), { gateFile(rule = "stars") }, functions)
        assertTrue(renamed.toString(), renamed.any { it.startsWith("quiz-gate: g.json says its rule is stars") })
    }

    @Test
    fun `the runner fails on a listed rule with no examples`() {
        val problems = runRules(plant("quiz-gate" to "android"), { gateFile(examples = false) }, functions)
        assertTrue(problems.toString(), "quiz-gate: no examples" in problems)
    }

    @Test
    fun `the runner fails on an app listed with no function`() {
        val problems = runRules(plant("quiz-gate" to "android"), { gateFile() }, emptyMap())
        assertTrue(problems.toString(), "quiz-gate: listed for android but has no function" in problems)
    }

    @Test
    fun `the runner fails when nothing ran`() {
        assertEquals(listOf("nothing ran"), runRules(plant("quiz-gate" to "web"), { gateFile() }, emptyMap()))
    }

    @Test
    fun `best has no mastered field`() {
        // Mastered is worked out by lessonStatus, never stored (FR-32, FR-48).
        assertFalse(Best.serializer().descriptor.elementNames.any { it.equals("mastered", ignoreCase = true) })
    }
}
