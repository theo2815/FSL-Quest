package ph.fslquest.app.real

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestDispatcher
import org.robolectric.RuntimeEnvironment
import ph.fslquest.app.AppContainer
import ph.fslquest.core.BuildKind
import ph.fslquest.core.CameraEntry
import ph.fslquest.core.CameraState
import ph.fslquest.core.Clock
import ph.fslquest.core.Content
import ph.fslquest.core.Rng
import ph.fslquest.core.SignId
import ph.fslquest.data.ContentLoader
import ph.fslquest.data.FslDatabase
import ph.fslquest.data.Opened
import ph.fslquest.signcheck.ScriptedChecker
import ph.fslquest.signcheck.SignCheckerFactory
import ph.fslquest.signcheck.createUnavailableChecker

// What a test of a real state holder is handed (S2-15b): S2-20, S2-22, S2-24 and S2-26 reuse it.

const val NOW = "2026-12-05T09:00:00.000Z"

/** The time stands still until a test moves it. */
class FakeClock(var at: String = NOW) : Clock {
    override fun now() = at
}

/**
 * Holds the save of a changed best row from [hold] to [release]: its change time is read on the database's own thread, so
 * the save can be stopped there. The run is saved before it and the badges after it. Make it on the test's thread.
 */
class HoldingClock : Clock {
    private val test = Thread.currentThread()
    private val saving = CountDownLatch(1)
    private val free = CountDownLatch(1)
    @Volatile private var holds = false
    val held: Boolean get() = saving.count == 0L

    fun hold() { holds = true }

    fun release() = free.countDown()

    override fun now(): String {
        if (holds && Thread.currentThread() !== test) {
            saving.countDown()
            free.await(10, TimeUnit.SECONDS)
        }
        return NOW
    }
}

/** Replays [ints] in a loop, each taken modulo the bound: the website's replayRng. */
class ReplayRng(private vararg val ints: Int) : Rng {
    private var next = 0
    override fun int(maxExclusive: Int) = if (ints.isEmpty()) 0 else ints[next++ % ints.size] % maxExclusive
}

/** A Room database in memory, what the app gets when the phone refuses storage: FslDatabase.open on a path it cannot open. */
fun memoryDb(): Opened {
    val notAFolder = File.createTempFile("not-a-folder", ".txt").apply { deleteOnExit() }
    return FslDatabase.open(RuntimeEnvironment.getApplication(), File(notAFolder, "x.db").path)
}

// Room is not on this module's class path, so the statement goes in by reflection.
fun Opened.sql(s: String) {
    fun Any.call(name: String): Any = javaClass.getMethod(name).invoke(this)!!
    (db as Any).call("getOpenHelper").call("getWritableDatabase").let { it.javaClass.getMethod("execSQL", String::class.java).invoke(it, s) }
}

// The website's stand-in checker; ScriptedChecker is in :signcheck src/debug, which both unit-test variants (devDebug, studyDebug) see.
typealias FakeChecker = ScriptedChecker

/**
 * Ends [holders] and waits until none of their work is left; call it before Dispatchers.resetMain. A camera screen can show
 * while the item's last save is still on the database's own thread: its return to Main as Main is reset fails this test or
 * the next one ("Dispatchers.Main is used concurrently with setting it").
 */
fun TestDispatcher.end(holders: List<ViewModel>) {
    val jobs = holders.map { it.viewModelScope.coroutineContext.job }
    jobs.forEach { it.cancel() }
    val end = System.currentTimeMillis() + 10_000
    while (true) {
        scheduler.advanceUntilIdle()
        if (jobs.all { it.isCompleted }) return
        check(System.currentTimeMillis() < end) { "a holder's work did not end" }
        Thread.sleep(2)
    }
}

/**
 * The real content the build packs into the assets: shared/content, with a dev build's camera list, android/camera-list.json
 * (S3-31a). A test that must not meet a camera step uses [cameralessContent].
 */
fun realContent(): Content = ContentLoader.fromAssets(RuntimeEnvironment.getApplication().assets, BuildKind.DEV)

/** The real content with no camera sign, whatever the real list holds: the website's emptyCameraList. */
fun cameralessContent(): Content = realContent().copy(camera = emptyList())

/** One camera sign on a camera-less base: the website's oneSignCameraList. */
fun contentWithCameraSign(sign: String = "sign-a", state: CameraState = CameraState.DRAFT, base: Content = cameralessContent()): Content =
    base.copy(camera = listOf(CameraEntry(SignId(sign), state)))

/** sign-a and sign-b, both draft: the website's twoSignCameraList. */
fun contentWithTwoCameraSigns(): Content =
    cameralessContent().copy(camera = listOf(CameraEntry(SignId("sign-a"), CameraState.DRAFT), CameraEntry(SignId("sign-b"), CameraState.DRAFT)))

/**
 * The app's container over the real content with no camera sign (so every test stays quiz-only whatever the real list
 * holds), the real numbers, a database in memory, the clock, rng and online given, and a checker that never fakes a pass.
 */
fun testContainer(
    clock: Clock = FakeClock(),
    rng: Rng = ReplayRng(0),
    online: Flow<Boolean> = flowOf(true),
    opened: Opened = memoryDb(),
    content: Content = cameralessContent(),
    checker: SignCheckerFactory = ::createUnavailableChecker,
) = AppContainer(RuntimeEnvironment.getApplication(), BuildKind.DEV, clock, rng, opened, online, content, checker)
