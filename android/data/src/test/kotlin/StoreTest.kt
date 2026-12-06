package ph.fslquest.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import ph.fslquest.core.Clock
import ph.fslquest.core.NoteEvent
import ph.fslquest.core.SignId
import ph.fslquest.core.applyNote
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.AnswerMark
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.rules.Best

/** The device stores (data-model.md, the device part; F-012, F-185, F-187): what is saved comes back, merged and once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37]) // the app's own level; with no targetSdk in :data, Robolectric picks 24, below minSdk 29
class StoreTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val opened = mutableListOf<FslDatabase>()
    private fun open(name: String = "fsl.db") = FslDatabase.open(context, name).also { opened += it.db }

    @After
    fun close() = opened.forEach { it.close() }

    private var tick = 0
    private val clock = Clock { "2026-12-06T10:00:%02d.000Z".format(tick++) }

    private fun run(planId: String, savedAt: String, activity: Activity = Activity.LESSON) = SavedRun(
        Plan(planId, activity, listOf(Step.Note, Step.Sign(SignId("sign-a")))),
        RunState(v = 1, index = 1, phase = Phase.LEARN, answers = listOf(AnswerMark(0, right = true)), tries = 0, matched = 0, savedAt = savedAt),
    )

    private val passed = Best(quiz = 4, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-06T09:00:00.000Z")

    @Test
    fun `FR-02 a saved best result comes back after the database is reopened`() = runBlocking {
        val first = open("best.db")
        BestStore(first.db, clock).save("lesson-alphabet-1", passed)
        first.db.close()
        assertEquals(passed, BestStore(open("best.db").db, clock).get("lesson-alphabet-1"))
    }

    @Test
    fun `saving twice keeps the best of each field`() = runBlocking {
        val store = BestStore(open().db, clock)
        store.save("lesson-alphabet-1", passed)
        val later = Best(quiz = 5, stars = 1, points = 10, completed = false, quizPassed = false, signCheckPassed = true, passedAt = null)
        val merged = Best(quiz = 5, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = true, passedAt = passed.passedAt)
        assertEquals(merged, store.save("lesson-alphabet-1", later))
        assertEquals(merged, store.get("lesson-alphabet-1"))
        assertEquals(mapOf("lesson-alphabet-1" to merged), store.all())
    }

    @Test
    fun `saving the same result twice changes nothing`() = runBlocking {
        val db = open().db
        val store = BestStore(db, clock)
        store.save("lesson-alphabet-1", passed)
        val row = db.best().get("lesson-alphabet-1")
        store.save("lesson-alphabet-1", passed)
        assertEquals(row, db.best().get("lesson-alphabet-1")) // changedAt too: nothing was written
        assertEquals(1, store.all().size)
    }

    @Test
    fun `SR-13 a run comes back after the database is reopened`() = runBlocking {
        val first = open("run.db")
        val saved = run("lesson-alphabet-1", "2026-12-06T10:00:00.000Z")
        RunStore(first.db).save("lesson-alphabet-1", saved)
        first.db.close()
        assertEquals(saved, RunStore(open("run.db").db).get("lesson-alphabet-1"))
    }

    @Test
    fun `a run row that does not decode is ignored`() = runBlocking {
        val db = open().db
        val store = RunStore(db)
        db.runs().put(RunRow("lesson-alphabet-1", json = "{\"plan\":{\"id\":\"x\",\"activity\":\"lesson\",\"steps\":[{\"kind\":\"dance\"}]}}", savedAt = "2026-12-06T11:00:00.000Z"))
        db.runs().put(RunRow("lesson-alphabet-2", json = "not json", savedAt = "2026-12-06T12:00:00.000Z"))
        val outOfRange = run("lesson-alphabet-4", "2026-12-06T13:00:00.000Z").let { it.copy(state = it.state.copy(answers = listOf(AnswerMark(9, right = true)))) }
        db.runs().put(RunRow("lesson-alphabet-4", Json.encodeToString(SavedRun.serializer(), outOfRange), outOfRange.state.savedAt))
        assertNull(store.get("lesson-alphabet-1"))
        assertNull(store.get("lesson-alphabet-4")) // decodes, but answers a step the plan does not have
        assertNull(store.latest())
        val good = run("lesson-alphabet-3", "2026-12-06T10:00:00.000Z")
        store.save("lesson-alphabet-3", good)
        assertEquals(good, store.latest())
    }

    @Test
    fun `one run row per plan and latest is the newest saved`() = runBlocking {
        val store = RunStore(open().db)
        store.save("lesson-alphabet-1", run("lesson-alphabet-1", "2026-12-06T10:00:00.000Z"))
        val other = run("lesson-alphabet-2", "2026-12-06T10:00:05.000Z")
        store.save("lesson-alphabet-2", other)
        val newest = run("lesson-alphabet-1", "2026-12-06T10:00:09.000Z")
        store.save("lesson-alphabet-1", newest)
        store.save("practice-1", run("practice-1", "2026-12-06T10:00:20.000Z", Activity.PRACTICE)) // never saved (F-187)
        assertEquals(newest, store.latest())
        assertEquals(other, store.get("lesson-alphabet-2"))
        assertNull(store.get("practice-1"))
        store.clear("lesson-alphabet-1")
        assertNull(store.get("lesson-alphabet-1"))
        assertEquals(other, store.latest())
    }

    @Test
    fun `a note joins on a miss and leaves on the next right`() = runBlocking {
        val store = NoteStore(open().db)
        val sign = SignId("sign-a")
        val missed = applyNote(null, sign, NoteEvent.MISSED, "2026-12-06T10:00:00.000Z")!!
        store.save(missed)
        assertEquals(listOf(missed), store.all())
        store.save(applyNote(store.all().single(), sign, NoteEvent.RIGHT, "2026-12-06T10:01:00.000Z")!!)
        assertFalse(store.all().single().missed)
        assertNull(store.all().single().missedAt)
    }

    @Test
    fun `a badge is kept once`() = runBlocking {
        val store = BadgeStore(open().db)
        store.add("first-lesson", "2026-12-06T10:00:00.000Z")
        store.add("first-lesson", "2026-12-07T10:00:00.000Z")
        assertEquals(listOf(BadgeRow("first-lesson", "2026-12-06T10:00:00.000Z")), store.all())
    }

    @Test
    fun `settings keep language and pause`() = runBlocking {
        SettingsStore(context).save(lang = "fil", paused = true)
        SettingsStore(context).save(paused = false) // only the arguments given are written
        assertEquals(SettingsRow(lang = "fil", paused = false, firstOpenDone = false), SettingsStore(context).get())
    }

    @Test
    fun `first open is false until marked`() = runBlocking {
        val store = SettingsStore(context)
        assertNull(store.get())
        store.save(firstOpenDone = true)
        assertEquals(SettingsRow(lang = null, paused = null, firstOpenDone = true), store.get())
    }

    @Test
    fun `storage that cannot be opened falls back to memory`() = runBlocking {
        // A folder under a file cannot be made on any system, so SQLite cannot create the database there.
        val file = File.createTempFile("not-a-folder", ".txt").apply { deleteOnExit() }
        val o = open(File(file, "x.db").path)
        assertEquals(StoreMode.MEMORY, o.mode)
        BestStore(o.db, clock).save("lesson-alphabet-1", passed) // the run still works, in memory
        assertEquals(passed, BestStore(o.db, clock).get("lesson-alphabet-1"))
        assertEquals(StoreMode.DEVICE, open("ok.db").mode)
    }

    @Test
    fun `online is false with no network and true with one`() = runBlocking {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val network = cm.activeNetwork!!
        val none = ShadowNetworkCapabilities.newInstance()
        val internet = ShadowNetworkCapabilities.newInstance().also { shadowOf(it).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) }
        shadowOf(cm).setNetworkCapabilities(network, none)
        assertFalse(Connectivity(context).online.first())
        shadowOf(cm).setNetworkCapabilities(network, internet)
        assertTrue(Connectivity(context).online.first())
        // Then the system's callback moves it: lost, then back.
        val seen = async(Dispatchers.Unconfined) { Connectivity(context).online.take(3).toList() }
        shadowOf(cm).networkCallbacks.forEach { it.onLost(network) }
        shadowOf(cm).networkCallbacks.forEach { it.onCapabilitiesChanged(network, internet) }
        assertEquals(listOf(true, false, true), seen.await())
    }
}
