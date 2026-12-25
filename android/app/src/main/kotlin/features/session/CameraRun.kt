package ph.fslquest.app.features.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import ph.fslquest.core.Content
import ph.fslquest.core.NoteEvent
import ph.fslquest.core.Numbers
import ph.fslquest.core.SignId
import ph.fslquest.core.TriesAction
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.triesAction
import ph.fslquest.data.Text
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckState
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.MissHint
import ph.fslquest.signcheck.SignChecker
import ph.fslquest.signcheck.SignCheckerFactory

/** What the holder is told, once per answer; it saves before the next screen shows (NFR-40). */
sealed interface CameraOutcome {
    data class Passed(val sign: SignId, val tryNo: Int) : CameraOutcome
    data class Missed(val sign: SignId, val tryNo: Int) : CameraOutcome
    data class NotPassed(val sign: SignId) : CameraOutcome
    data object Skipped : CameraOutcome
    data object ItemOver : CameraOutcome
}

/** The screen of the run. [at] is the sign's place in the item; tryNo counts from one again after the demo replay. */
sealed interface CameraScreen {
    data object Permission : CameraScreen
    data class Loading(val failed: CheckerFailure? = null) : CameraScreen
    data class Problem(val problem: CameraProblem) : CameraScreen
    data class Ready(val at: Int, val tryNo: Int, val handsSeen: Boolean) : CameraScreen
    data class Signing(val at: Int, val tryNo: Int, val reason: CannotSeeReason? = null) : CameraScreen
    data class Passed(val at: Int) : CameraScreen
    data class Missed(
        val at: Int, val tryNo: Int? = null, val hint: MissHint? = null, val replay: Boolean = false, val onlySkip: Boolean = false,
    ) : CameraScreen
    data class NotPassed(val at: Int) : CameraScreen
}

/**
 * The camera run of a lesson, Challenge, Final Quest, Practice and camera-only holder (S3-24a; F-191, F-218, F-222), the
 * twin of the website's camerarun.ts: the one owner of when the checker starts and stops (FR-54), and of the screen a
 * camera item shows. It never holds, stores or logs a frame or a hand point (FR-42). All of it runs on [scope]'s one
 * thread (the holder's main thread), and a checker calls its listeners there. Each value of [stopSignal] parks the run.
 */
class CameraRun(
    private val checker: SignCheckerFactory,
    private val numbers: Numbers,
    private val activity: Activity,
    private val scope: CoroutineScope,
    stopSignal: Flow<Unit>,
    private val onOutcome: suspend (CameraOutcome) -> Unit,
) {
    /** A pass being saved. A Skip tap then only moves on to the passed screen: a skip saved now would undo the pass (F-473). */
    private class Save(var movedOn: Boolean = false)

    private val _screen = MutableStateFlow<CameraScreen?>(null)
    val screen: StateFlow<CameraScreen?> = _screen
    private val on = MutableStateFlow(false)
    private val dark = MutableStateFlow(false)

    /** The one fact every camera mark is drawn from (FR-54): the checker's camera is, or may be, open, also while it loads. */
    val cameraOn: Boolean get() = on.value

    /** The room is too dark to see a hand (FR-51); it uses no try and holds nothing back. */
    val tooDark: Boolean get() = dark.value

    /** The checker of the run, for its live picture; null after a stop. */
    val activeChecker: SignChecker? get() = running

    /** Every change a holder draws again for: the screen, and the camera going on or off, or the room dark or light, under the same screen. */
    val changes: Flow<Any?> = merge(_screen, on, dark)
    var signs: List<SignId> = emptyList()
        private set
    private var at = 0
    private var misses = IntArray(0)
    private var allowed = false
    private var running: SignChecker? = null
    private var unlisten: () -> Unit = {}
    private var unlistenCamera: () -> Unit = {}
    private var asking: Job? = null // the start or the try the checker is still busy with; never a save
    private var saving: Save? = null
    private var skipping = false
    private var gen = 0 // the checker's: a late start or answer of an earlier one is dropped
    private var itemGen = 0 // the item's: a late save of an item left by Skip, stop or a new begin is dropped

    init {
        scope.launch { stopSignal.collect { park() } }
    }

    private fun batchTryNo() = misses[at] % numbers.tries.base + 1

    private fun ready() = CameraScreen.Ready(at, batchTryNo(), handsSeen = running?.state == CheckState.HANDS_SEEN)

    /** Work that waits for the checker. It is known before it runs, so [stopChecker] can always end it. */
    private fun ask(work: suspend () -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY) { work() }
        asking = job
        job.start()
    }

    private fun stopChecker() {
        gen += 1
        asking?.cancel() // a slow start must not turn the camera on after the stop
        asking = null
        unlisten()
        unlisten = {}
        unlistenCamera()
        unlistenCamera = {}
        on.value = false
        dark.value = false
        val c = running
        running = null
        try {
            c?.stop()
        } catch (_: Exception) { // a camera that closes badly never ends the app or holds the learner on the screen
        }
    }

    private fun leaveItem() {
        itemGen += 1
        saving = null
        stopChecker()
    }

    private fun fail(failure: CheckerFailure) {
        stopChecker()
        _screen.value = when (failure) {
            CheckerFailure.LOAD, CheckerFailure.TOO_OLD, CheckerFailure.STOPPED -> CameraScreen.Loading(failure)
            CheckerFailure.REFUSED, CheckerFailure.MISSING, CheckerFailure.IN_USE, CheckerFailure.BLOCKED ->
                CameraScreen.Problem(CameraProblem.valueOf(failure.name))
        }
    }

    /** A camera item of [signs]. The first one of a run asks before the camera starts (FR-46). */
    fun begin(signs: List<SignId>) {
        if (signs.isEmpty() || skipping) return
        leaveItem()
        this.signs = signs
        at = 0
        misses = IntArray(signs.size)
        if (allowed) startChecker() else _screen.value = CameraScreen.Permission
    }

    /** Turn on camera, and every later "try the camera again". A phone too old for the checker gets no second try. */
    fun allow() {
        val s = _screen.value
        val may = s is CameraScreen.Permission || s is CameraScreen.Problem || (s is CameraScreen.Missed && s.replay) ||
            (s is CameraScreen.Loading && s.failed != null && s.failed != CheckerFailure.TOO_OLD)
        if (may && !skipping) startChecker()
    }

    /** Shows [next]. Ready, or a miss with a try left, needs the camera: a lost one shows the stopped screen, as in a try. */
    private fun showIfCamera(next: CameraScreen?) {
        val needsCamera = next is CameraScreen.Ready || (next is CameraScreen.Missed && !next.replay && !next.onlySkip)
        if (needsCamera && !cameraOn) fail(CheckerFailure.STOPPED) else _screen.value = next
    }

    private fun startChecker() {
        allowed = true
        stopChecker()
        val mine = gen
        _screen.value = CameraScreen.Loading()
        val c = try {
            checker().also { made ->
                running = made
                unlisten = made.onState { state ->
                    val s = _screen.value
                    if (mine == gen && s is CameraScreen.Ready && state != CheckState.LOADING) _screen.value = s.copy(handsSeen = state == CheckState.HANDS_SEEN)
                }
                unlistenCamera = made.onCamera {
                    on.value = made.cameraOn
                    val lightIsBack = dark.value && !made.tooDark
                    dark.value = made.tooDark
                    val s = _screen.value
                    // The light is back in the try after a too-dark answer: ask for the sign again, still no try used (FR-51).
                    showIfCamera(if (lightIsBack && s is CameraScreen.Signing && s.reason == CannotSeeReason.TOO_DARK) s.copy(reason = null) else s)
                }
            }
        } catch (e: Exception) {
            return fail(CheckerFailure.LOAD)
        }
        ask {
            val failure = try {
                withTimeout(numbers.signCheck.loadLimitSeconds * 1000L) { c.start() }
                null
            } catch (e: TimeoutCancellationException) {
                CheckerFailure.LOAD
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                (e as? CheckerError)?.failure ?: CheckerFailure.LOAD
            }
            if (mine != gen) return@ask
            asking = null
            if (failure != null) return@ask fail(failure)
            on.value = c.cameraOn
            showIfCamera(ready())
        }
    }

    fun startTry() {
        val s = _screen.value
        val c = running
        if (c == null || !cameraOn || skipping) return
        if (s !is CameraScreen.Ready && !(s is CameraScreen.Missed && !s.replay && !s.onlySkip)) return
        val mine = gen
        val item = itemGen
        val sign = signs[at]
        val tryNo = batchTryNo()
        _screen.value = CameraScreen.Signing(at, tryNo)
        ask {
            var answered = false
            try {
                while (true) {
                    val answer = c.tryOnce(sign, numbers.signCheck.tryWindowSeconds * 1000L)
                    if (mine != gen) return@ask
                    answered = answer !is CheckAnswer.CannotSee
                    if (answered) asking = null // from here on it is a save, which leaving the screen must not cut off
                    when (answer) {
                        CheckAnswer.Matched -> return@ask passed(sign, mine, item)
                        is CheckAnswer.NotMatched -> return@ask missed(sign, answer.hint, mine, item)
                        is CheckAnswer.CannotSee -> _screen.value = CameraScreen.Signing(at, tryNo, answer.reason) // no try is used (FR-51)
                    }
                    yield() // a quick run of these never holds back a Skip tap (FR-45)
                    if (mine != gen) return@ask
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { // the checker broke in the try (a stopped one may throw too), or the answer could not be saved
                if (if (answered) item == itemGen else mine == gen) fail(CheckerFailure.STOPPED)
            }
        }
    }

    private suspend fun passed(sign: SignId, mine: Int, item: Int) {
        val save = Save().also { saving = it }
        try {
            onOutcome(CameraOutcome.Passed(sign, misses[at] + 1))
        } finally {
            if (saving === save) saving = null
        }
        if (item != itemGen || save.movedOn) return
        if (mine == gen) {
            _screen.value = CameraScreen.Passed(at)
        } else { // parked while it was saved: the pass stands, and the camera waits to be asked for again
            stopChecker()
            afterPassParked()
        }
    }

    private suspend fun missed(sign: SignId, hint: MissHint, mine: Int, item: Int) {
        val action = triesAction(activity, misses[at], canSee = true, numbers)
        misses[at] += 1
        val over = action == TriesAction.NOT_PASSED_NEXT_ITEM
        onOutcome(if (over) CameraOutcome.NotPassed(sign) else CameraOutcome.Missed(sign, misses[at]))
        if (item != itemGen || (mine != gen && !over)) return // parked: the permission screen stays
        _screen.value = when (action) {
            TriesAction.TRY_AGAIN -> return showIfCamera(CameraScreen.Missed(at, batchTryNo(), hint))
            TriesAction.ONLY_SKIP -> CameraScreen.Missed(at, hint = hint, onlySkip = true)
            TriesAction.REPLAY_DEMO_THEN_3_MORE -> CameraScreen.Missed(at, replay = true).also { stopChecker() }
            TriesAction.NOT_PASSED_NEXT_ITEM -> CameraScreen.NotPassed(at).also { stopChecker() }
        }
    }

    fun tryAgain() {
        when (val s = _screen.value) {
            is CameraScreen.Missed -> if (s.replay) allow() else startTry()
            is CameraScreen.Problem, is CameraScreen.Loading -> allow()
            else -> Unit
        }
    }

    fun next() {
        val s = _screen.value
        if (skipping) return
        if (s is CameraScreen.Passed && at + 1 < signs.size) {
            at += 1
            showIfCamera(ready())
        } else if (s is CameraScreen.Passed || s is CameraScreen.NotPassed) {
            leaveItem()
            val item = itemGen
            _screen.value = null
            scope.launch { if (!itemOver() && item == itemGen) _screen.value = s } // not saved: Next is there to tap again
        }
    }

    /** False when the holder could not save the move to the next step. */
    private suspend fun itemOver(): Boolean = try {
        onOutcome(CameraOutcome.ItemOver)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /** Skip for now (FR-45): the whole item is skipped, whatever the screen. */
    fun skip() {
        val s = _screen.value ?: return
        if (skipping) return
        val save = saving
        if (save != null && !save.movedOn && s is CameraScreen.Signing) {
            save.movedOn = true
            _screen.value = CameraScreen.Passed(s.at)
            return
        }
        skipping = true
        leaveItem()
        val item = itemGen
        scope.launch {
            try {
                onOutcome(CameraOutcome.Skipped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (item != itemGen) return@launch
                skipping = false
                return@launch fail(CheckerFailure.STOPPED)
            }
            if (item != itemGen) return@launch
            _screen.value = null
            skipping = false
            itemOver() // the skip is saved: it never comes back as a failed screen that could start the camera
        }
    }

    /** The holder is left: the camera goes off now, and no late answer counts (FR-54). */
    fun stop() {
        skipping = false
        leaveItem()
        _screen.value = null
    }

    /** [stop], and the next [begin] asks for the camera again. */
    fun reset() {
        stop()
        allowed = false
    }

    /** The app left the screen (FR-54): the camera goes off, and it and every later item wait for Turn on camera. */
    private fun park() {
        allowed = false
        val s = _screen.value
        if (s == null || skipping || s is CameraScreen.NotPassed) return
        stopChecker()
        if (s is CameraScreen.Passed) afterPassParked() else _screen.value = CameraScreen.Permission
    }

    /** The passed sign is not asked again: the next sign's permission, or the last sign's passed screen. */
    private fun afterPassParked() {
        if (at + 1 < signs.size) {
            at += 1
            _screen.value = CameraScreen.Permission
        } else {
            _screen.value = CameraScreen.Passed(at)
        }
    }
}

/** An outcome's engine event: the only place that knows the engine's camera events (S3-22). */
fun afterOutcome(plan: Plan, state: RunState, o: CameraOutcome, now: String): RunState = when (o) {
    // The engine gives a pass to the item's next open sign, so only a sign of this item with no pass yet is told to it: a
    // reopened item asks its first sign again, and a failed save can leave an earlier item's screen up (FR-34, FR-38).
    is CameraOutcome.Passed -> {
        val asked = (plan.steps.getOrNull(state.index) as? Step.Camera)?.signs.orEmpty()
        val had = state.answers.any { it.step == state.index && it.right && it.sign == o.sign }
        if (o.sign in asked && !had) advance(plan, state, RunEvent.Answer(right = true), now) else state
    }
    is CameraOutcome.Missed -> advance(plan, state, RunEvent.Answer(right = false), now)
    is CameraOutcome.NotPassed -> advance(plan, state, RunEvent.NotPassed, now)
    CameraOutcome.Skipped -> advance(plan, state, RunEvent.Skip, now)
    CameraOutcome.ItemOver -> if (state.phase == Phase.CAMERA) advance(plan, state, RunEvent.Next, now) else state
}

/** An outcome's note for its sign (FR-67). */
fun outcomeNote(o: CameraOutcome): NoteEvent? = when (o) {
    is CameraOutcome.Passed -> if (o.tryNo == 1) NoteEvent.FIRST_TRY_PASS else NoteEvent.RIGHT
    is CameraOutcome.Missed -> NoteEvent.MISSED
    is CameraOutcome.NotPassed, CameraOutcome.Skipped, CameraOutcome.ItemOver -> null
}

/** The camera screens, shared by every holder that has a camera step; [CameraScreens] draws them. */
sealed interface CameraView : LessonView, ChallengeView, FinalQuestView, PracticeRunView, SignCheckLaterView {
    /** The dark room's message shows on this screen. */
    val tooDark: Boolean get() = false

    data class Permission(val state: CameraPermissionState) : CameraView
    data class CheckerLoading(val state: CheckerLoadingState) : CameraView
    data class Ready(val state: SignCheckReadyState) : CameraView { override val tooDark get() = state.tooDark }
    data class Signing(val state: SigningState) : CameraView { override val tooDark get() = state.tooDark }
    data class Passed(val state: SignPassedState) : CameraView
    data class Missed(val state: SignMissedState) : CameraView { override val tooDark get() = state.tooDark }
    data class Problem(val state: CameraProblemState) : CameraView
    data class ItemNotPassed(val state: ItemNotPassedState) : CameraView
}

data class CameraViewArgs(
    val run: CameraRun,
    val content: Content,
    val plan: Plan,
    val state: RunState,
    val header: Header,
    val text: Text,
    val numbers: Numbers,
)

/** The view of the run's screen, in ready words, or null when no camera screen shows. */
fun cameraView(a: CameraViewArgs): CameraView? {
    val s = a.run.screen.value ?: return null
    val header = a.header
    val lang = a.text.lang.code
    val signs = a.run.signs
    val base = a.numbers.tries.base
    val onStep = a.plan.steps.getOrNull(a.state.index) is Step.Camera
    val before = if (onStep) a.plan.steps.take(a.state.index).count { it is Step.Camera } else 0
    val count = Count(before + 1, maxOf(1, a.plan.steps.count { it is Step.Camera }))
    fun data(at: Int) = a.content.signs.getValue(signs[at])
    fun ref(at: Int) = SignRef(signs[at], data(at).meaning[lang])
    fun row(at: Int) = if (signs.size < 2) null else signs.indices.map {
        RowSign(ref(it), if (it < at) RowMark.PASSED else if (it == at) RowMark.NOW else RowMark.UP_NEXT)
    }
    return when (s) {
        CameraScreen.Permission -> CameraView.Permission(CameraPermissionState(header))
        is CameraScreen.Loading -> CameraView.CheckerLoading(CheckerLoadingState(header, s.failed))
        is CameraScreen.Problem -> CameraView.Problem(CameraProblemState(header, s.problem))
        is CameraScreen.Ready -> CameraView.Ready(
            SignCheckReadyState(header, count, ref(s.at), Count(s.tryNo, base), row(s.at), s.handsSeen, data(s.at).media?.photo, a.run.tooDark)
        )
        is CameraScreen.Signing -> CameraView.Signing(
            SigningState(header, count, ref(s.at), Count(s.tryNo, base), s.reason, a.run.cameraOn, row(s.at), a.run.tooDark)
        )
        is CameraScreen.Passed -> CameraView.Passed(SignPassedState(header, count, ref(s.at), a.run.cameraOn))
        is CameraScreen.Missed -> {
            val miss = s.hint?.let { Miss(Count(s.tryNo ?: base, base), it, data(s.at).tip?.get(lang), s.onlySkip) } // no hint: the demo replay
            CameraView.Missed(SignMissedState(header, count, ref(s.at), miss, data(s.at).media?.photo, a.run.tooDark))
        }
        is CameraScreen.NotPassed -> CameraView.ItemNotPassed(ItemNotPassedState(header, count, ref(s.at), data(s.at).tip?.get(lang)))
    }
}
