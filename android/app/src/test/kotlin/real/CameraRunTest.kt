package ph.fslquest.app.real

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ph.fslquest.app.features.session.CameraOutcome
import ph.fslquest.app.features.session.CameraProblem
import ph.fslquest.app.features.session.CameraRun
import ph.fslquest.app.features.session.CameraScreen
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.CameraViewArgs
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.Miss
import ph.fslquest.app.features.session.RowMark
import ph.fslquest.app.features.session.SignRef
import ph.fslquest.app.features.session.afterOutcome
import ph.fslquest.app.features.session.cameraView
import ph.fslquest.app.features.session.outcomeNote
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.NoteEvent
import ph.fslquest.core.SignId
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.AnswerMark
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.startRun
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.CannotSee
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.CheckState
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.SignChecker

/** The camera run (S3-24a; F-191, F-218, F-222, F-233, F-473): the twin of the website's camerarun.test.ts. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class CameraRunTest {
    private val c = testContainer()
    private val check = c.numbers.signCheck

    private class Rig(val run: CameraRun, val outcomes: List<CameraOutcome>, val checkers: List<FakeChecker>, val leave: MutableSharedFlow<Unit>) {
        val screen get() = run.screen.value
    }

    /** A run on virtual time. [save] is what the holder does with an outcome; every checker made is kept. */
    private fun TestScope.rig(
        vararg script: CheckAnswer,
        activity: Activity = Activity.LESSON,
        failStart: CheckerFailure? = null,
        beforeReady: (suspend () -> Unit)? = null,
        checker: SignChecker? = null,
        save: suspend (CameraOutcome) -> Unit = {},
    ): Rig {
        val outcomes = mutableListOf<CameraOutcome>()
        val checkers = mutableListOf<FakeChecker>()
        val leave = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val make = { checker ?: FakeChecker(script.toList(), failStart, beforeReady).also { checkers += it } }
        val run = CameraRun(make, c.numbers, activity, backgroundScope, leave) { outcomes += it; save(it) }
        runCurrent() // the stop signal is listened to
        return Rig(run, outcomes, checkers, leave)
    }

    /** A checker that is ready at once and answers when the test does. */
    private class HeldChecker : SignChecker {
        val answer = CompletableDeferred<CheckAnswer>()
        var stops = 0
        override val state = CheckState.READY
        override fun onState(listener: (CheckState) -> Unit): () -> Unit = {}
        override suspend fun start() {}
        override suspend fun tryOnce(sign: SignId, windowMs: Long) = answer.await()
        override fun stop() { stops += 1 }
    }

    /** A checker that says when its camera opens and is lost, as the real one does. */
    private class DeviceChecker(vararg given: CheckAnswer, private val answers: Channel<CheckAnswer>? = null) : SignChecker {
        private val script = given.toMutableList()
        private var heard: () -> Unit = {}
        val loaded = CompletableDeferred<Unit>()
        override var cameraOn = false
            private set
        override val state = CheckState.READY
        override fun onState(listener: (CheckState) -> Unit): () -> Unit = {}
        override fun onCamera(listener: () -> Unit): () -> Unit = { heard = {} }.also { heard = listener }
        override suspend fun start() {
            if (loaded.isCompleted) camera(true) // a later start: allowed and loaded already
            loaded.await()
        }
        override suspend fun tryOnce(sign: SignId, windowMs: Long) = answers?.receive() ?: script.removeAt(0)
        override fun stop() = camera(false)
        fun camera(on: Boolean) {
            cameraOn = on
            heard()
        }
        override var tooDark = false
            private set
        fun dark(now: Boolean) {
            tooDark = now
            heard()
        }
    }

    private fun TestScope.ready(d: DeviceChecker, signs: List<SignId> = listOf(A), save: suspend (CameraOutcome) -> Unit = {}): Rig {
        val r = allowed(rig(checker = d, save = save), signs)
        tap { d.camera(true); d.loaded.complete(Unit) }
        assertTrue(r.run.cameraOn && r.screen is CameraScreen.Ready)
        return r
    }

    private fun TestScope.allowed(r: Rig, signs: List<SignId> = listOf(A)): Rig = r.apply {
        run.begin(signs)
        run.allow()
        runCurrent()
    }

    private fun TestScope.tap(f: () -> Unit) {
        f()
        runCurrent()
    }

    private fun plan(activity: Activity = Activity.LESSON, vararg items: List<SignId> = arrayOf(listOf(A))) =
        Plan("lesson-alphabet-1", activity, items.map { Step.Camera(it) })

    private fun viewOf(r: Rig, p: Plan = plan(), s: RunState = startRun(p, NOW)) =
        cameraView(CameraViewArgs(r.run, c.content, p, s, HEADER, c.text, c.numbers))

    /** The dark room's message on the run's screen now; null on a screen with no camera view. */
    private fun darkOn(r: Rig): Boolean? = when (val v = viewOf(r)) {
        is CameraView.Ready -> v.state.tooDark
        is CameraView.Signing -> v.state.tooDark
        is CameraView.Missed -> v.state.tooDark
        else -> null
    }

    @Test
    fun `FR-51 a dark room shows on the ready, signing and missed screens, is drawn at once, and uses no try`() = runTest {
        val d = DeviceChecker(CannotSee(CannotSeeReason.TOO_DARK), NotMatched(MissHint.MORE_LIGHT), Matched)
        val r = ready(d)
        val drawn = mutableListOf<Boolean?>()
        backgroundScope.launch { r.run.changes.collect { drawn += darkOn(r) } } // as the holders draw it
        runCurrent()
        assertEquals(false, drawn.last())
        tap { d.dark(true) }
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false) to true, r.screen to drawn.last())
        tap { r.run.startTry() } // Start still works
        assertEquals(CameraScreen.Missed(0, 2, MissHint.MORE_LIGHT) to true, r.screen to drawn.last())
        assertEquals("the dark answer used no try", listOf(CameraOutcome.Missed(A, 1)), r.outcomes)
        tap { d.dark(false) }
        assertEquals(false, drawn.last())
        tap { d.dark(true) }
        tap { r.run.skip() } // and so does Skip for now
        assertTrue(CameraOutcome.Skipped in r.outcomes)
        assertFalse("nothing is dark once the camera is off", r.run.tooDark)
    }

    @Test
    fun `FR-51 when the light is back after a too-dark answer the strip stops saying it is dark, still the same try`() = runTest {
        val answers = Channel<CheckAnswer>()
        val d = DeviceChecker(answers = answers)
        val r = ready(d)
        tap { d.dark(true) }
        tap { r.run.startTry() }
        assertEquals(true, darkOn(r))
        tap { answers.trySend(CannotSee(CannotSeeReason.TOO_DARK)) }
        assertEquals(CameraScreen.Signing(0, 1, CannotSeeReason.TOO_DARK) to true, r.screen to darkOn(r))
        tap { d.dark(false) }
        assertEquals(CameraScreen.Signing(0, 1) to false, r.screen to darkOn(r))
        // Another reason stays: the light has nothing to do with it.
        tap { answers.trySend(CannotSee(CannotSeeReason.NO_HAND)) }
        tap { d.dark(true) }
        tap { d.dark(false) }
        assertEquals(CameraScreen.Signing(0, 1, CannotSeeReason.NO_HAND), r.screen)
    }

    @Test
    fun `FR-54 the passed screen knows the camera is still on, and that it went off when the app was left`() = runTest {
        val r = allowed(rig(Matched))
        tap { r.run.startTry() }
        assertTrue(r.run.cameraOn && (viewOf(r) as CameraView.Passed).state.cameraOn)
        tap { r.leave.tryEmit(Unit) }
        assertFalse(r.run.cameraOn || (viewOf(r) as CameraView.Passed).state.cameraOn)
    }

    @Test
    fun `FR-54 while it loads the camera is off until it may open, then on`() = runTest {
        val d = DeviceChecker()
        val r = allowed(rig(checker = d))
        val drawn = mutableListOf<Boolean>()
        backgroundScope.launch { r.run.changes.collect { drawn += r.run.cameraOn } } // as the holders draw it
        runCurrent()
        assertEquals(CameraScreen.Loading() to false, r.screen to drawn.last())
        tap { d.camera(true) }
        assertEquals(CameraScreen.Loading() to true, r.screen to drawn.last())
        tap { d.camera(false) } // lost before the checker is ready
        assertEquals(CameraScreen.Loading() to false, r.screen to drawn.last())
        tap { d.loaded.complete(Unit) }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED), r.screen)
    }

    @Test
    fun `FR-54 a camera lost on the ready or missed screen shows the stopped screen, as one lost in a try does`() = runTest {
        val onReady = DeviceChecker()
        val r = ready(onReady)
        tap { onReady.camera(false) }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED) to false, r.screen to r.run.cameraOn)
        val onMissed = DeviceChecker(NotMatched(MissHint.MORE_LIGHT))
        val m = ready(onMissed)
        tap { m.run.startTry() }
        assertEquals(CameraScreen.Missed(0, 2, MissHint.MORE_LIGHT), m.screen)
        tap { onMissed.camera(false) }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED) to false, m.screen to m.run.cameraOn)
    }

    @Test
    fun `FR-54 a camera lost on the passed screen keeps the pass with the mark off, and Next shows the stopped screen`() = runTest {
        val d = DeviceChecker(Matched)
        val r = ready(d, listOf(A, B))
        tap { r.run.startTry() }
        assertTrue((viewOf(r) as CameraView.Passed).state.cameraOn)
        tap { d.camera(false) }
        assertFalse((viewOf(r) as CameraView.Passed).state.cameraOn)
        tap { r.run.next() }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED), r.screen)
    }

    @Test
    fun `FR-44 FR-54 a camera lost when no try is left keeps the missed screen, with the camera off`() = runTest {
        val miss = NotMatched(MissHint.MORE_LIGHT)
        val d = DeviceChecker(miss, miss, miss, miss, miss, miss)
        val r = ready(d)
        repeat(3) { tap { r.run.startTry() } }
        tap { r.run.tryAgain() } // after the demo replay: the camera again
        repeat(3) { tap { r.run.startTry() } }
        val last = CameraScreen.Missed(0, hint = MissHint.MORE_LIGHT, onlySkip = true)
        assertEquals(last to true, r.screen to r.run.cameraOn)
        tap { d.camera(false) }
        assertEquals(last to false, r.screen to r.run.cameraOn)
    }

    @Test
    fun `FR-46 begin shows the permission screen the first time and starts no checker`() = runTest {
        val r = rig()
        r.run.begin(emptyList())
        assertNull(r.screen) // an item with no sign is no item
        tap { r.run.begin(listOf(A)) }
        assertEquals(CameraScreen.Permission, r.screen)
        assertEquals(listOf(A), r.run.signs)
        assertFalse(r.run.cameraOn)
        assertTrue(r.checkers.isEmpty())
        tap { r.run.startTry(); r.run.tryAgain(); r.run.next() } // only Turn on camera starts it
        assertEquals(CameraScreen.Permission, r.screen)
        assertTrue(r.checkers.isEmpty())
    }

    @Test
    fun `allow shows loading, then ready for the first sign, and starts the checker once`() = runTest {
        val r = rig(beforeReady = { delay(200) })
        r.run.begin(listOf(A))
        r.run.allow()
        assertEquals(CameraScreen.Loading(), r.screen)
        assertFalse(r.run.cameraOn)
        tap { r.run.allow() } // a second tap starts nothing more
        advanceTimeBy(200)
        runCurrent()
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false), r.screen)
        assertTrue(r.run.cameraOn)
        assertEquals(1, r.checkers.single().starts)
    }

    @Test
    fun `the second item of a run skips the permission screen`() = runTest {
        val r = allowed(rig(Matched))
        tap { r.run.startTry() }
        tap { r.run.next() }
        assertNull(r.screen)
        r.run.begin(listOf(B))
        assertEquals(CameraScreen.Loading(), r.screen)
        runCurrent()
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false), r.screen)
        assertEquals(listOf(1, 1), r.checkers.map { it.starts })
        r.run.reset() // forgets that the camera was allowed
        assertEquals(listOf(1, 1), r.checkers.map { it.stops })
        r.run.begin(listOf(B))
        assertEquals(CameraScreen.Permission, r.screen)
    }

    @Test
    fun `a hands-seen state shows on the ready screen`() = runTest {
        val r = allowed(rig())
        val checker = r.checkers.single()
        checker.handsSeen(true)
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = true), r.screen)
        checker.handsSeen(false)
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false), r.screen)
        r.run.stop()
        checker.start()
        checker.handsSeen(true) // the run listens no more
        assertNull(r.screen)
    }

    @Test
    fun `a start that fails with refused, missing, in-use or blocked shows the problem screen`() = runTest {
        for (failure in listOf(CheckerFailure.REFUSED, CheckerFailure.MISSING, CheckerFailure.IN_USE, CheckerFailure.BLOCKED)) {
            val r = allowed(rig(failStart = failure))
            assertEquals(CameraScreen.Problem(CameraProblem.valueOf(failure.name)), r.screen)
            assertFalse(r.run.cameraOn)
            assertEquals(1, r.checkers.single().stops)
            tap { r.run.tryAgain() }
            assertEquals(2, r.checkers.size)
        }
    }

    @Test
    fun `a start that fails with load, too-old or stopped shows loading with that failure`() = runTest {
        for (failure in listOf(CheckerFailure.LOAD, CheckerFailure.TOO_OLD, CheckerFailure.STOPPED)) {
            val r = allowed(rig(failStart = failure))
            assertEquals(CameraScreen.Loading(failure), r.screen)
            assertFalse(r.run.cameraOn)
            assertEquals(1, r.checkers.single().stops)
            tap { r.run.tryAgain() }
            assertEquals(if (failure == CheckerFailure.TOO_OLD) 1 else 2, r.checkers.size) // a phone too old gets no second try
            assertEquals(CameraScreen.Loading(failure), r.screen)
        }
        val broken = allowed(rig(beforeReady = { error("not a CheckerError") }))
        assertEquals(CameraScreen.Loading(CheckerFailure.LOAD), broken.screen)
        val none = CameraRun({ error("no model file") }, c.numbers, Activity.LESSON, backgroundScope, MutableSharedFlow()) {}
        none.begin(listOf(A))
        none.allow() // a checker that cannot even be made is one that did not load
        assertEquals(CameraScreen.Loading(CheckerFailure.LOAD), none.screen.value)
    }

    @Test
    fun `a start slower than loadLimitSeconds shows loading failed load and stops the checker`() = runTest {
        val limit = check.loadLimitSeconds * 1000L
        val r = allowed(rig(beforeReady = { delay(limit + 5000) }))
        advanceTimeBy(limit - 1)
        assertEquals(CameraScreen.Loading(), r.screen)
        advanceTimeBy(2)
        assertEquals(CameraScreen.Loading(CheckerFailure.LOAD), r.screen)
        assertFalse(r.run.cameraOn)
        assertEquals(1, r.checkers.single().stops)
        advanceTimeBy(10_000) // the late start changes nothing
        assertEquals(CameraScreen.Loading(CheckerFailure.LOAD), r.screen)
    }

    @Test
    fun `a matched try reports passed with tryNo 1 and shows passed`() = runTest {
        val held = HeldChecker()
        val r = allowed(rig(checker = held))
        tap { r.run.startTry() }
        assertEquals(CameraScreen.Signing(0, 1), r.screen)
        tap { held.answer.complete(Matched) }
        assertEquals(listOf(CameraOutcome.Passed(A, 1)), r.outcomes)
        assertEquals(CameraScreen.Passed(0), r.screen)
    }

    @Test
    fun `FR-52 a not-matched try reports missed and shows missed with the hint`() = runTest {
        val r = allowed(rig(NotMatched(MissHint.MORE_LIGHT)))
        tap { r.run.startTry() }
        assertEquals(listOf(CameraOutcome.Missed(A, 1)), r.outcomes)
        assertEquals(CameraScreen.Missed(0, tryNo = 2, hint = MissHint.MORE_LIGHT), r.screen)
        assertTrue(r.run.cameraOn)
    }

    @Test
    fun `FR-51 a cannot-see answer uses no try, shows its reason and asks again`() = runTest {
        val r = rig(CannotSee(CannotSeeReason.TOO_DARK), Matched)
        val seen = mutableListOf<CameraScreen?>()
        backgroundScope.launch { r.run.screen.collect { seen += it } }
        allowed(r)
        tap { r.run.startTry() }
        assertTrue("$seen", CameraScreen.Signing(0, 1, CannotSeeReason.TOO_DARK) in seen)
        assertEquals(listOf(A, A), r.checkers.single().asked)
        assertEquals(listOf(CameraOutcome.Passed(A, 1)), r.outcomes)
        // A camera that never sees a hand still lets Skip for now through (FR-45).
        val blind = object : SignChecker by FakeChecker(emptyList()) {
            override suspend fun tryOnce(sign: SignId, windowMs: Long) = CannotSee(CannotSeeReason.NO_HAND)
        }
        val b = allowed(rig(checker = blind))
        b.run.startTry()
        backgroundScope.launch { b.run.skip() }
        runCurrent()
        assertEquals(listOf(CameraOutcome.Skipped, CameraOutcome.ItemOver), b.outcomes)
    }

    @Test
    fun `FR-44 in a lesson the third miss shows the demo replay with the camera off`() = runTest {
        val r = allowed(rig(NotMatched(MissHint.MORE_LIGHT), NotMatched(MissHint.MOVE_CLOSER_OR_FARTHER), NotMatched(MissHint.SIGN_SLOWER)))
        tap { r.run.startTry() }
        assertEquals(CameraScreen.Missed(0, tryNo = 2, hint = MissHint.MORE_LIGHT), r.screen)
        tap { r.run.tryAgain() }
        assertEquals(CameraScreen.Missed(0, tryNo = 3, hint = MissHint.MOVE_CLOSER_OR_FARTHER), r.screen)
        assertEquals(0, r.checkers.single().stops)
        tap { r.run.tryAgain() }
        assertEquals(CameraScreen.Missed(0, replay = true), r.screen)
        assertFalse(r.run.cameraOn)
        assertEquals(1, r.checkers.single().stops)
        assertEquals(listOf(1, 2, 3).map { CameraOutcome.Missed(A, it) }, r.outcomes)
    }

    @Test
    fun `FR-44 after the replay three more tries come and the sixth miss leaves only Skip`() = runTest {
        val slower = NotMatched(MissHint.SIGN_SLOWER)
        val r = allowed(rig(slower, slower, slower))
        repeat(3) { tap { if (it == 0) r.run.startTry() else r.run.tryAgain() } }
        assertEquals(CameraScreen.Missed(0, replay = true), r.screen)
        tap { r.run.startTry() } // the camera is off: no try starts from here
        assertEquals(3, r.outcomes.size)
        tap { r.run.tryAgain() } // the camera again, counting from one
        assertEquals(2, r.checkers.size)
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false), r.screen)
        tap { r.run.startTry() }
        assertEquals(CameraScreen.Missed(0, tryNo = 2, hint = MissHint.SIGN_SLOWER), r.screen)
        repeat(2) { tap { r.run.tryAgain() } }
        val last = CameraScreen.Missed(0, hint = MissHint.SIGN_SLOWER, onlySkip = true)
        assertEquals(last, r.screen)
        assertEquals((1..6).map { CameraOutcome.Missed(A, it) }, r.outcomes)
        tap { r.run.tryAgain(); r.run.startTry() }
        assertEquals(last, r.screen)
        assertEquals(6, r.outcomes.size)
        tap { r.run.skip() }
        assertEquals(listOf(CameraOutcome.Skipped, CameraOutcome.ItemOver), r.outcomes.takeLast(2))
    }

    @Test
    fun `FR-44 in a Final Quest the third miss reports not-passed and shows not-passed`() = runTest {
        val light = NotMatched(MissHint.MORE_LIGHT)
        val r = allowed(rig(light, light, light, activity = Activity.FINAL))
        repeat(3) { tap { if (it == 0) r.run.startTry() else r.run.tryAgain() } }
        assertEquals(CameraScreen.NotPassed(0), r.screen)
        assertFalse(r.run.cameraOn)
        assertEquals(1, r.checkers.single().stops)
        assertEquals(listOf(CameraOutcome.Missed(A, 1), CameraOutcome.Missed(A, 2), CameraOutcome.NotPassed(A)), r.outcomes)
        tap { r.leave.tryEmit(Unit) } // the item is over and the camera off: nothing to park
        assertEquals(CameraScreen.NotPassed(0), r.screen)
        tap { r.run.next() }
        assertNull(r.screen)
        assertEquals(CameraOutcome.ItemOver, r.outcomes.last())
        assertEquals(1, r.checkers.single().stops)
    }

    @Test
    fun `a three-sign item moves on after each pass and each sign keeps its own tries`() = runTest {
        val r = allowed(
            rig(NotMatched(MissHint.MORE_LIGHT), Matched, Matched, NotMatched(MissHint.MORE_LIGHT), NotMatched(MissHint.SIGN_SLOWER), Matched),
            listOf(A, B, C),
        )
        tap { r.run.startTry() }
        tap { r.run.tryAgain() }
        assertEquals(CameraScreen.Passed(0), r.screen)
        tap { r.run.next() }
        assertEquals(CameraScreen.Ready(1, 1, handsSeen = false), r.screen)
        assertTrue(r.run.cameraOn)
        assertEquals(0, r.checkers.single().stops)
        tap { r.run.startTry() }
        tap { r.run.next() }
        assertEquals(CameraScreen.Ready(2, 1, handsSeen = false), r.screen)
        tap { r.run.startTry() }
        repeat(2) { tap { r.run.tryAgain() } }
        assertEquals(CameraScreen.Passed(2), r.screen)
        tap { r.run.next() }
        assertNull(r.screen)
        assertFalse(r.run.cameraOn)
        assertEquals(1, r.checkers.single().stops)
        assertEquals(
            listOf(
                CameraOutcome.Missed(A, 1), CameraOutcome.Passed(A, 2), CameraOutcome.Passed(B, 1),
                CameraOutcome.Missed(C, 1), CameraOutcome.Missed(C, 2), CameraOutcome.Passed(C, 3), CameraOutcome.ItemOver,
            ),
            r.outcomes,
        )
    }

    @Test
    fun `FR-45 Skip for now on any screen reports skipped then item-over, stops the camera and clears the screen`() = runTest {
        val rigs = mapOf(
            "Permission" to rig().apply { run.begin(listOf(A, B)) },
            "Loading" to allowed(rig(beforeReady = { delay(5000) }), AB),
            "Problem" to allowed(rig(failStart = CheckerFailure.REFUSED), AB),
            "Ready" to allowed(rig(), AB),
            "Signing" to allowed(rig(checker = HeldChecker()), AB).also { r -> tap { r.run.startTry() } },
            "Passed" to allowed(rig(Matched), AB).also { r -> tap { r.run.startTry() } },
            "Missed" to allowed(rig(NotMatched(MissHint.MORE_LIGHT)), AB).also { r -> tap { r.run.startTry() } },
        )
        for ((name, r) in rigs) {
            assertEquals(name, r.screen!!::class.simpleName)
            val before = r.outcomes.size
            tap { r.run.skip(); r.run.skip() } // the second tap is dropped
            assertNull(name, r.screen)
            assertFalse(name, r.run.cameraOn)
            assertEquals(name, listOf(CameraOutcome.Skipped, CameraOutcome.ItemOver), r.outcomes.drop(before))
            for (made in r.checkers) assertEquals(name, 1, made.stops)
        }
        tap { rigs.getValue("Ready").run.skip() } // no screen, nothing to skip
        assertEquals(2, rigs.getValue("Ready").outcomes.size)
    }

    @Test
    fun `FR-54 stop stops the checker once, within cameraOffWithinMs, clears the screen and a second stop does nothing`() = runTest {
        val held = HeldChecker()
        val r = allowed(rig(checker = held))
        tap { r.run.startTry() }
        val at = currentTime
        r.run.stop()
        assertEquals(1, held.stops)
        assertTrue(currentTime - at <= check.cameraOffWithinMs)
        assertNull(r.screen)
        assertFalse(r.run.cameraOn)
        r.run.stop()
        tap { r.run.allow() } // a stopped run does not turn the camera on again
        assertEquals(1, held.stops)
        assertNull(r.screen)
        tap { held.answer.complete(Matched) } // a late answer is dropped
        assertTrue(r.outcomes.isEmpty())
        assertNull(r.screen)

        // A start or a try still running ends with the stop, so a slow start cannot turn the camera on afterwards.
        var finished = 0
        val slow = object : SignChecker by FakeChecker(emptyList()) {
            override suspend fun start() { delay(100); finished += 1 }
            override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer { delay(100); finished += 1; return Matched }
            override fun stop() = error("the camera did not close cleanly") // never a crash
        }
        val s = allowed(rig(checker = slow))
        s.run.stop()
        advanceTimeBy(200)
        assertEquals(0, finished)
        allowed(s)
        advanceTimeBy(101)
        tap { s.run.startTry() }
        assertEquals(CameraScreen.Signing(0, 1), s.screen)
        s.run.stop()
        advanceTimeBy(200)
        assertEquals(1, finished) // the second start only
    }

    @Test
    fun `FR-54 the stop signal parks the run with the camera off and the permission screen`() = runTest {
        val r = allowed(rig(Matched), AB)
        tap { r.leave.tryEmit(Unit) }
        assertEquals(1, r.checkers[0].stops)
        assertFalse(r.run.cameraOn)
        assertEquals(CameraScreen.Permission, r.screen)
        tap { r.run.allow() }
        assertEquals(CameraScreen.Ready(0, 1, handsSeen = false), r.screen)
        tap { r.run.startTry() }
        tap { r.leave.tryEmit(Unit) } // on a passed sign: the next sign waits for the camera
        assertEquals(listOf(1, 1), r.checkers.map { it.stops })
        assertEquals(CameraScreen.Permission, r.screen)
        tap { r.run.allow() }
        assertEquals(CameraScreen.Ready(1, 1, handsSeen = false), r.screen)
        tap { r.run.startTry() }
        var changes = 0
        backgroundScope.launch { r.run.changes.collect { changes += 1 } }
        runCurrent()
        changes = 0
        tap { r.leave.tryEmit(Unit) } // the last sign stays passed, and the holder still hears that the camera went off
        assertEquals(CameraScreen.Passed(1), r.screen)
        assertFalse(r.run.cameraOn)
        assertTrue(changes > 0)
        tap { r.run.next() }
        tap { r.run.begin(listOf(C)) } // and the next item asks for the camera again
        assertEquals(CameraScreen.Permission, r.screen)
        assertEquals(3, r.checkers.size) // the three allowed above, and no more

        // Away while a pass is saved: the pass stands, and the camera stays off.
        val gate = CompletableDeferred<Unit>()
        val s = allowed(rig(Matched, save = { gate.await() }), AB)
        tap { s.run.startTry() }
        tap { s.leave.tryEmit(Unit) }
        tap { s.run.allow() }
        tap { gate.complete(Unit) }
        assertEquals(CameraScreen.Permission, s.screen)
        assertFalse(s.run.cameraOn)
        tap { s.run.allow() }
        assertEquals(CameraScreen.Ready(1, 1, handsSeen = false), s.screen)

        // Away in a try: a checker that throws as it is stopped leaves the permission screen.
        val held = HeldChecker()
        val t = allowed(rig(checker = held))
        tap { t.run.startTry() }
        tap { t.leave.tryEmit(Unit) }
        tap { held.answer.completeExceptionally(CheckerError(CheckerFailure.STOPPED)) }
        assertEquals(CameraScreen.Permission, t.screen)

        // Away between two items: the next item asks first, so no camera starts in the background.
        val between = allowed(rig(Matched))
        tap { between.run.startTry() }
        tap { between.run.next() }
        tap { between.leave.tryEmit(Unit) }
        tap { between.run.begin(listOf(B)) }
        assertEquals(CameraScreen.Permission, between.screen)
        assertEquals(1, between.checkers.size)
    }

    @Test
    fun `a pass that fails to save stops the camera and shows loading failed stopped`() = runTest {
        val r = allowed(rig(Matched, save = { error("no space") }))
        tap { r.run.startTry() }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED), r.screen)
        assertFalse(r.run.cameraOn)
        assertEquals(1, r.checkers.single().stops)
        var full = true // the move to the next step fails: Next is there to tap again, and a skip stays a skip
        val over = allowed(rig(Matched, save = { check(it != CameraOutcome.ItemOver || !full) }))
        tap { over.run.startTry() }
        tap { over.run.next() }
        assertEquals(CameraScreen.Passed(0), over.screen)
        full = false
        tap { over.run.next() }
        assertNull(over.screen)
        val skipped = allowed(rig(save = { check(it != CameraOutcome.ItemOver) }))
        tap { skipped.run.skip() }
        assertNull(skipped.screen)
        val used = allowed(rig()) // a checker that breaks in the try ends the same way
        tap { used.run.startTry() }
        assertEquals(CameraScreen.Loading(CheckerFailure.STOPPED), used.screen)
        assertEquals(1, used.checkers.single().stops)
    }

    @Test
    fun `F-473 a Skip tap while the pass is saving records no skip and shows passed`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val r = allowed(rig(Matched, save = { gate.await() }), AB)
        tap { r.run.startTry() }
        assertEquals(CameraScreen.Signing(0, 1), r.screen)
        tap { r.run.skip() }
        assertEquals(CameraScreen.Passed(0), r.screen)
        tap { r.run.next() }
        tap { gate.complete(Unit) } // the save ends late: the next sign's screen stays
        assertEquals(CameraScreen.Ready(1, 1, handsSeen = false), r.screen)
        assertEquals(listOf(CameraOutcome.Passed(A, 1)), r.outcomes)
        assertTrue(r.run.cameraOn)
    }

    @Test
    fun `F-473 FR-45 Skip during a save that never ends shows passed at once and records no skip`() = runTest {
        val r = allowed(rig(Matched, CannotSee(CannotSeeReason.NO_HAND), save = { if (it is CameraOutcome.Passed) awaitCancellation() }), AB)
        tap { r.run.startTry() }
        r.run.skip()
        assertEquals(CameraScreen.Passed(0), r.screen)
        advanceTimeBy(60_000)
        assertEquals(listOf(CameraOutcome.Passed(A, 1)), r.outcomes)
        tap { r.run.next() }
        assertEquals(CameraScreen.Ready(1, 1, handsSeen = false), r.screen)
        r.run.startTry()
        tap { r.run.skip() } // the next sign's Skip is its own: that sign was never passed
        assertNull(r.screen)
        assertEquals(listOf(CameraOutcome.Skipped, CameraOutcome.ItemOver), r.outcomes.drop(1))
    }

    @Test
    fun `afterOutcome maps each outcome to its engine event`() {
        val p = plan()
        val s0 = startRun(p, NOW)
        val s1 = afterOutcome(p, s0, CameraOutcome.Missed(A, 1), NOW)
        assertEquals(1 to emptyList<AnswerMark>(), s1.tries to s1.answers)
        assertSame(s1, afterOutcome(p, s1, CameraOutcome.ItemOver, NOW)) // the item is still open
        val s2 = afterOutcome(p, s1, CameraOutcome.Passed(A, 2), NOW)
        assertEquals(listOf(AnswerMark(0, right = true, sign = A)), s2.answers)
        val s3 = afterOutcome(p, s2, CameraOutcome.ItemOver, NOW)
        assertEquals(Phase.DONE, s3.phase)
        assertSame(s3, afterOutcome(p, s3, CameraOutcome.ItemOver, NOW))
        val skipped = afterOutcome(p, s0, CameraOutcome.Skipped, NOW)
        assertEquals(Phase.DONE to listOf(AnswerMark(0, right = false, skipped = true)), skipped.phase to skipped.answers)
        val f = plan(Activity.FINAL)
        val notPassed = afterOutcome(f, startRun(f, NOW), CameraOutcome.NotPassed(A), NOW)
        assertEquals(Phase.DONE to listOf(AnswerMark(0, right = false, notPassed = true)), notPassed.phase to notPassed.answers)
    }

    @Test
    fun `outcomeNote gives first-try-pass on try 1, right after more tries, missed for a miss and nothing for not-passed`() {
        assertEquals(NoteEvent.FIRST_TRY_PASS, outcomeNote(CameraOutcome.Passed(A, 1)))
        assertEquals(NoteEvent.RIGHT, outcomeNote(CameraOutcome.Passed(A, 2)))
        assertEquals(NoteEvent.MISSED, outcomeNote(CameraOutcome.Missed(A, 1)))
        for (o in listOf(CameraOutcome.NotPassed(A), CameraOutcome.Skipped, CameraOutcome.ItemOver)) assertNull(outcomeNote(o))
    }

    @Test
    fun `cameraView draws a view for each screen of the run and null with no screen`() = runTest {
        val base = c.numbers.tries.base
        val a = SignRef(A, "Letter A")
        val r = rig(NotMatched(MissHint.MORE_LIGHT), Matched, beforeReady = { delay(1) })
        assertNull(viewOf(r))
        tap { r.run.begin(listOf(A)) }
        assertEquals(HEADER, (viewOf(r) as CameraView.Permission).state.header)
        tap { r.run.allow() }
        assertNull((viewOf(r) as CameraView.CheckerLoading).state.failure)
        advanceTimeBy(2)
        r.checkers.single().handsSeen(true)
        val ready = (viewOf(r) as CameraView.Ready).state
        assertEquals(listOf(Count(1, 1), a, Count(1, base), null, true), listOf(ready.count, ready.sign, ready.tries, ready.row, ready.handsSeen))
        tap { r.run.startTry() }
        assertEquals(Miss(Count(2, base), MissHint.MORE_LIGHT), (viewOf(r) as CameraView.Missed).state.miss)
        tap { r.run.tryAgain() }
        assertEquals(a, (viewOf(r) as CameraView.Passed).state.sign)

        val refused = allowed(rig(failStart = CheckerFailure.MISSING))
        assertEquals(CameraProblem.MISSING, (viewOf(refused) as CameraView.Problem).state.problem)

        val slower = NotMatched(MissHint.SIGN_SLOWER)
        val lost = allowed(rig(slower, slower, slower, activity = Activity.FINAL))
        repeat(3) { tap { if (it == 0) lost.run.startTry() else lost.run.tryAgain() } }
        assertEquals(a, (viewOf(lost) as CameraView.ItemNotPassed).state.sign)

        val replay = allowed(rig(slower, slower, slower))
        repeat(3) { tap { if (it == 0) replay.run.startTry() else replay.run.tryAgain() } }
        assertNull((viewOf(replay) as CameraView.Missed).state.miss)
        tap { replay.run.tryAgain() }
        repeat(3) { tap { if (it == 0) replay.run.startTry() else replay.run.tryAgain() } }
        assertEquals(Miss(Count(base, base), MissHint.SIGN_SLOWER, onlySkip = true), (viewOf(replay) as CameraView.Missed).state.miss)

        // The second of two items, three signs in a row: the count, and each sign's own mark.
        val row = listOf(A, B, C)
        val p = plan(Activity.CHALLENGE, listOf(A), row)
        val three = allowed(rig(Matched), row)
        tap { three.run.startTry() }
        tap { three.run.next() }
        val second = (viewOf(three, p, startRun(p, NOW).copy(index = 1)) as CameraView.Ready).state
        assertEquals(Count(2, 2), second.count)
        assertEquals(SignRef(B, "Letter B"), second.sign)
        assertEquals(listOf(RowMark.PASSED, RowMark.NOW, RowMark.UP_NEXT), second.row!!.map { it.mark })
        assertEquals(row, second.row.map { it.sign.id })
        assertEquals(Count(1, 2), (viewOf(three, p, startRun(p, NOW).copy(index = 2)) as CameraView.Ready).state.count) // past the last step
    }

    @Test
    fun `the signing view says camera on only while the camera is on`() = runTest {
        val r = allowed(rig(checker = HeldChecker()))
        tap { r.run.startTry() }
        val state = (viewOf(r) as CameraView.Signing).state
        assertTrue(r.run.cameraOn && state.cameraOn)
        assertNull(state.reason)
        val blind = object : SignChecker by FakeChecker(emptyList()) {
            private var asked = 0
            override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer =
                if (asked++ == 0) CannotSee(CannotSeeReason.TOO_FAR) else awaitCancellation()
        }
        val b = allowed(rig(checker = blind))
        tap { b.run.startTry() }
        assertEquals(CannotSeeReason.TOO_FAR, (viewOf(b) as CameraView.Signing).state.reason)
        tap { b.leave.tryEmit(Unit) }
        assertFalse(b.run.cameraOn)
        assertTrue(viewOf(b) is CameraView.Permission) // off, no view says it is on
    }

    @Test
    fun `cameraView sets photoPath from sign media photo on the ready and missed views`() = runTest {
        val slower = NotMatched(MissHint.SIGN_SLOWER)
        val r = allowed(rig(slower, slower, slower))
        assertEquals("media/alphabet/a.webp", (viewOf(r) as CameraView.Ready).state.photoPath)
        tap { r.run.startTry() }
        assertEquals("media/alphabet/a.webp", (viewOf(r) as CameraView.Missed).state.photoPath)
        repeat(2) { tap { r.run.tryAgain() } }
        val replay = (viewOf(r) as CameraView.Missed).state
        assertNull(replay.miss)
        assertEquals("media/alphabet/a.webp", replay.photoPath)
    }

    private companion object {
        val A = SignId("sign-a")
        val B = SignId("sign-b")
        val C = SignId("sign-c")
        val AB = listOf(A, B)
        val HEADER = Header(typed = "Lesson 1 · A to E", part = 2)
    }
}
