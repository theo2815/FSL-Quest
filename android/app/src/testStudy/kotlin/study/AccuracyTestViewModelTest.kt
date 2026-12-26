package ph.fslquest.app.study

import android.Manifest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ActivityScenario
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.COUNTS_FILE
import ph.fslquest.app.FslApplication
import ph.fslquest.app.features.accuracytest.AccuracyTestActivity
import ph.fslquest.app.features.accuracytest.AccuracyTestStore
import ph.fslquest.app.features.accuracytest.AccuracyTestViewModel
import ph.fslquest.app.features.accuracytest.View
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.app.real.contentWithTwoCameraSigns
import ph.fslquest.app.real.testContainer
import ph.fslquest.core.Intent
import ph.fslquest.core.Outcome
import ph.fslquest.core.SignId
import ph.fslquest.core.parseRows
import ph.fslquest.core.tallyLines
import ph.fslquest.data.TextKeys
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckState
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.SignChecker

private val A = SignId("sign-a")
private val B = SignId("sign-b")
private val ANSWERS = mapOf(
    Outcome.MATCHED to CheckAnswer.Matched,
    Outcome.NOT_MATCHED to CheckAnswer.NotMatched(MissHint.MORE_LIGHT),
    Outcome.CANT_SEE to CheckAnswer.CannotSee(CannotSeeReason.NO_HAND),
)

/** No camera: it is ready and answers when the test says so. [on] is what the real one's camera would be. */
private class HeldChecker(private val stubborn: Boolean = false) : SignChecker {
    val ready = CompletableDeferred<Unit>()
    val answer = CompletableDeferred<CheckAnswer>()
    val asked = mutableListOf<SignId>()
    var on = false
    override val state = CheckState.READY
    override fun onState(listener: (CheckState) -> Unit): () -> Unit = {}
    override suspend fun start() {
        on = true
        if (stubborn) withContext(NonCancellable) { ready.await() } else ready.await()
    }
    override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer {
        asked += sign
        return answer.await()
    }
    override fun stop() { on = false }
}

/** Test mode's holder on its real store (FR-129, FR-54): what is counted, what is not, and when the camera is on. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class AccuracyTestViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val main = UnconfinedTestDispatcher()
    private val checkers = mutableListOf<HeldChecker>()
    private val counts by lazy { File(tmp.root, COUNTS_FILE) }
    private val out by lazy { tmp.newFolder("out") }
    private val owner = ViewModelStore()
    private var holders = 0

    @Before
    fun mainIsTheTests() = Dispatchers.setMain(main)

    @After
    fun end() {
        owner.clear()
        Dispatchers.resetMain()
    }

    private fun holder(outDir: File? = out, make: () -> HeldChecker = ::HeldChecker) = AccuracyTestViewModel(
        testContainer(content = contentWithTwoCameraSigns(), checker = { make().also { checkers += it } }), AccuracyTestStore(counts, outDir),
    ).also { owner.put("vm${holders++}", it) }

    private val AccuracyTestViewModel.now get() = state.value

    /** One whole try that ends in [outcome]. */
    private fun AccuracyTestViewModel.run(outcome: Outcome) {
        onTry()
        checkers.last().ready.complete(Unit)
        checkers.last().answer.complete(ANSWERS.getValue(outcome))
    }

    /** What the file holds, each count under its sign, mark and outcome; a 0 is left out. */
    private fun stored(file: File = counts): Map<Triple<String, Intent, Outcome>, Int> = if (!file.exists()) emptyMap() else parseRows(file.readText()).flatMap {
        listOf(Outcome.MATCHED to it.matched, Outcome.NOT_MATCHED to it.notMatched, Outcome.CANT_SEE to it.cantSee).map { (o, n) -> Triple(it.sign, it.intent, o) to n }
    }.filter { it.second != 0 }.toMap()

    @Test
    fun `FR-129 every result adds exactly one, to its own sign, mark and outcome`() {
        val vm = holder()
        val expected = mutableMapOf<Triple<String, Intent, Outcome>, Int>()
        repeat(2) {
            for (sign in listOf(A, B)) for (mark in Intent.entries) for (outcome in Outcome.entries) {
                vm.onPickSign(sign)
                vm.onIntent(mark)
                vm.run(outcome)
                expected.merge(Triple(sign.v, mark, outcome), 1, Int::plus)
                assertEquals(expected, stored())
                assertEquals(View.RESULT to outcome, vm.now.view to vm.now.outcome)
                assertEquals("the screen shows what is stored", tallyLines(parseRows(counts.readText())), vm.now.lines)
                assertEquals("the sign asked is the sign chosen", listOf(sign), checkers.last().asked)
                assertFalse("the camera is off after the try", checkers.last().on)
            }
        }
        assertEquals("the app opened again shows them", vm.now.lines, holder().now.lines)
    }

    @Test
    fun `one try at a time, with the sign and the mark it started with`() {
        val vm = holder()
        vm.onTry()
        for (loaded in listOf(false, true)) { // while the checker loads, and while it looks
            if (loaded) checkers.single().ready.complete(Unit)
            vm.onTry()
            vm.onPickSign(B)
            vm.onIntent(Intent.WRONG)
            vm.onRefused()
            assertEquals("no second camera", 1, checkers.size)
            assertEquals(View.TRYING, vm.now.view)
            assertEquals(A to Intent.CORRECT, vm.now.signs.single { it.chosen }.id to vm.now.intent)
            assertTrue(checkers.single().on)
        }
        checkers.single().answer.complete(CheckAnswer.Matched)
        assertEquals(mapOf(Triple(A.v, Intent.CORRECT, Outcome.MATCHED) to 1), stored())
    }

    @Test
    fun `a try with no camera picture, a stopped camera and one that did not start are not counted`() {
        fun notCounted(what: String, end: (HeldChecker) -> Unit) {
            val vm = holder()
            vm.onTry()
            end(checkers.last())
            assertEquals(what, View.PROBLEM, vm.now.view)
            assertEquals(what, emptyList<Any>(), vm.now.lines)
            assertFalse("$what: no counts file is made", counts.exists())
            assertFalse("$what: the camera is off", checkers.last().on)
        }
        // STOPPED is what the real checker says of both (TryRunner): no picture in a whole try, and a camera that ended.
        notCounted("stopped or no picture") { it.ready.complete(Unit); it.answer.completeExceptionally(CheckerError(CheckerFailure.STOPPED)) }
        notCounted("not started") { it.ready.completeExceptionally(CheckerError(CheckerFailure.IN_USE)) }
        notCounted("too slow to load") { main.scheduler.advanceTimeBy(60_000) }
        val vm = holder()
        val made = checkers.size
        vm.onRefused()
        assertEquals(View.PROBLEM, vm.now.view)
        assertEquals("refused: the camera is never opened", made, checkers.size)
    }

    @Test
    fun `FR-54 leaving turns the camera off at once, and the try that ran counts nothing`() {
        for (loaded in listOf(false, true)) for (leave in listOf<(AccuracyTestViewModel) -> Unit>({ it.stop() }, { owner.clear() })) {
            val vm = holder()
            vm.onTry()
            val checker = checkers.last()
            if (loaded) checker.ready.complete(Unit)
            assertTrue(checker.on)
            leave(vm)
            assertFalse(checker.on)
            assertEquals(View.IDLE, vm.now.view)
            checker.ready.complete(Unit)
            checker.answer.complete(CheckAnswer.Matched) // too late
            assertEquals(View.IDLE, vm.now.view)
            assertFalse(counts.exists())
        }
    }

    @Test
    fun `a left try that ends late does not count, and leaves the next try's camera on`() {
        val vm = holder { HeldChecker(stubborn = true) }
        vm.onTry()
        vm.stop()
        assertFalse("off at once, though the try has not ended", checkers[0].on)
        vm.onTry()
        checkers[0].answer.complete(CheckAnswer.NotMatched(MissHint.MORE_LIGHT))
        checkers[0].ready.complete(Unit)
        assertTrue(checkers[1].on)
        assertEquals(View.TRYING, vm.now.view)
        checkers[1].ready.complete(Unit)
        checkers[1].answer.complete(CheckAnswer.Matched)
        assertEquals(mapOf(Triple(A.v, Intent.CORRECT, Outcome.MATCHED) to 1), stored())
    }

    @Test
    fun `Clear saves the counts to a file first, and clears nothing when it cannot`() {
        holder(outDir = null).run {
            run(Outcome.MATCHED)
            val lines = now.lines
            onClear()
            assertTrue(now.failed)
            assertEquals("still shown", lines, now.lines)
            assertEquals("still stored", 1, stored().values.sum())
        }
        val vm = holder()
        vm.onClear()
        assertEquals(mapOf(Triple(A.v, Intent.CORRECT, Outcome.MATCHED) to 1), stored(File(out, vm.now.savedName!!)))
        assertEquals(emptyList<Any>(), vm.now.lines)
        assertEquals(emptyMap<Any, Int>(), stored())
        vm.run(Outcome.CANT_SEE)
        assertEquals("counting starts again", mapOf(Triple(A.v, Intent.CORRECT, Outcome.CANT_SEE) to 1), stored())
        val cleared = vm.now.lines
        vm.onSave()
        assertEquals("a save clears nothing", cleared, vm.now.lines)
        assertEquals(2, out.list()!!.size)
    }

    @Test
    fun `a result that cannot be written is told, not shown as counted, and the counts stay`() {
        counts.writeText("not a counts file")
        val vm = holder()
        assertTrue("told at the start", vm.now.failed)
        vm.run(Outcome.MATCHED)
        assertTrue(vm.now.failed)
        assertEquals(View.IDLE to null, vm.now.view to vm.now.outcome)
        assertEquals("not a counts file", counts.readText())
        assertFalse(checkers.last().on)
    }
}

/** The screen's own life on the phone (FR-54): any way out pauses it first. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class AccuracyTestActivityTest {
    @get:Rule val rule = createEmptyComposeRule()

    @Test
    fun `FR-54 a try that runs when the screen is paused ends, camera off, nothing counted`() {
        val app = RuntimeEnvironment.getApplication() as FslApplication
        val checker = HeldChecker()
        val c = testContainer(content = contentWithTwoCameraSigns(), checker = { checker })
        // The app makes its container itself, with the real camera: this puts the test's in its place.
        FslApplication::class.java.getDeclaredField("container\$delegate").apply { isAccessible = true }.set(app, lazyOf(c))
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        ActivityScenario.launch(AccuracyTestActivity::class.java).use {
            val button = rule.onNodeWithText(c.text.t(TextKeys.s43_try))
            button.performScrollTo().performClick()
            button.assertIsNotEnabled()
            assertTrue(checker.on)
            it.moveToState(Lifecycle.State.STARTED) // onPause, not yet onStop
            assertFalse(checker.on)
            it.moveToState(Lifecycle.State.RESUMED)
            button.assertIsEnabled()
        }
        assertFalse(File(app.filesDir, COUNTS_FILE).exists())
    }
}
