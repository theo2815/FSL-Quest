package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
import ph.fslquest.app.tried
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.StopKind
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.cardStops
import ph.fslquest.core.challengeStatus
import ph.fslquest.core.closeCall
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.bestOf
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.resumeRun
import ph.fslquest.core.engine.runResult
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.gateOpen
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MatchSide

/** The screen a Challenge shows: the website's ChallengeView. Its camera screens are [CameraView]'s. */
sealed interface ChallengeView {
    data object Loading : ChallengeView
    data class Start(val state: ChallengeStartState) : ChallengeView
    data class WatchPick(val state: WatchPickState) : ChallengeView
    data class Match(val state: MatchState) : ChallengeView
    data class Result(val state: ChallengeResultState) : ChallengeView
    data object Missing : ChallengeView
}

/**
 * The Challenge state holder (S2-24, S3-25a; F-012, F-059, F-083, F-217; FR-31, FR-34, FR-35, FR-45, FR-48, FR-128,
 * NFR-40), the website's createChallengeHolder: it plays a Challenge's saved run with core's engine as LessonViewModel
 * does, saves the run after every answer and merges its best result. Its camera item follows a passed quiz, before the
 * result. The rules stay in core. A Challenge earns no badge.
 */
class ChallengeViewModel(private val c: AppContainer, private val id: ChallengeId, private val text: Text = c.text) : ViewModel() {
    private val n = c.numbers
    private val camera = cameraSigns(c.content, c.kind)
    private val topic = c.content.topics.values.find { it.challenge.id == id }
    private val _view = MutableStateFlow<ChallengeView>(ChallengeView.Loading)
    val view: StateFlow<ChallengeView> = _view

    private var run: SavedRun? = null
    private var begun = false // past the start screen
    private var board = Board(step = -1)
    private var online = true
    private var busy = false // one event at a time: a second tap while a step saves is dropped
    private var failed = false // the store could not be read or written: [StoreFailed] shows
    private var gone = false // the run is left: no camera starts any more

    /** The one owner of the camera in this run (F-222): its screens' events go straight to it. */
    val cameraRun = CameraRun(c.checker, n, Activity.CHALLENGE, viewModelScope, c.stopCamera, ::onOutcome)

    init {
        viewModelScope.launch {
            load()
            render()
            c.online.collect {
                online = it
                render()
            }
        }
        viewModelScope.launch { cameraRun.changes.collect { render() } }
    }

    private fun fresh(): SavedRun {
        val plan = buildPlan(Activity.CHALLENGE, id.v, c.content, n, camera, c.rng)
        return SavedRun(plan, startRun(plan, c.clock.now()))
    }

    private suspend fun load() {
        failed = !tried { open() }
        if (failed) run = null
    }

    /** On [StoreFailed]: opens again from what is saved, which also saves a result's best row and rewards (F-188). */
    fun tryAgain() {
        if (!failed) return
        failed = false
        render()
        viewModelScope.launch {
            load()
            render()
        }
    }

    private suspend fun open() {
        if (topic == null) return // an ID anyone can send in an intent: no row is written for it
        val row = c.run.get(id.v)
        val made = fresh()
        val atResult = row?.state?.phase == Phase.RESULT || row?.state?.phase == Phase.DONE
        // A stored row is used only when it fits this Challenge (sameRun) and a camera item holds the quiz result before
        // it, without which no result could show. Else it starts again.
        if (row == null || !sameRun(row, made.plan, c.content) || (row.state.phase == Phase.CAMERA && row.state.result == null)) {
            run = made
            return
        }
        // At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
        if (atResult) c.best.save(id.v, bestOf(row.plan, row.state, n))
        val now = c.clock.now()
        val state = if (atResult) row.state else pastPassedItems(row.plan, resumeRun(row.plan, row.state, now), now)
        if (row.state.phase == Phase.CAMERA && state.phase == Phase.DONE) { // its last item had passed: completed only as it reopens
            c.run.save(id.v, SavedRun(row.plan, state))
            c.best.save(id.v, bestOf(row.plan, state, n))
        }
        run = SavedRun(row.plan, state)
        begun = true
        if (cameraAfterQuiz(row.plan, state)) toCamera(row.plan, state) else beginCamera() // the permission screen shows again
    }

    /** At a camera item: its first screen. Never once the run is left (FR-54). */
    private fun beginCamera() {
        val (plan, state) = run ?: return
        val at = plan.steps.getOrNull(state.index)
        if (state.phase == Phase.CAMERA && at is Step.Camera && !gone) cameraRun.begin(at.signs)
    }

    /** From the settled result straight to the camera item (F-217): the run is saved at it first. */
    private suspend fun toCamera(plan: Plan, settled: RunState) {
        save(plan, advance(plan, settled, RunEvent.Next, c.clock.now()))
        beginCamera()
    }

    /** A camera answer, as in LessonViewModel: the run, the sign's note and the best row are saved before the next screen
     *  shows (NFR-40). An item whose end could not be saved opens again, so Close and "Skip for now" stay on screen. */
    private suspend fun onOutcome(o: CameraOutcome) {
        try {
            withContext(NonCancellable) { saveOutcome(o) } // left by now, it is still saved to its end
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (o != CameraOutcome.ItemOver) throw e
            cameraRun.reset() // the camera never comes back on by itself: it is asked for again (FR-54)
        }
        if (o == CameraOutcome.ItemOver) {
            beginCamera()
            render()
        }
    }

    private suspend fun saveOutcome(o: CameraOutcome) {
        val (plan, state) = run ?: return
        val after = afterOutcome(plan, state, o, c.clock.now())
        if (after !== state) save(plan, after)
        val note = outcomeNote(o)
        val sign = (o as? CameraOutcome.Passed)?.sign ?: (o as? CameraOutcome.Missed)?.sign
        if (note != null && sign != null) noteCameraSign(c, sign, note, c.clock.now())
        c.best.save(id.v, bestOf(plan, after, n))
    }

    private fun step(onFail: () -> Unit = {}, f: suspend (SavedRun) -> Unit) {
        val r = run ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                if (!tried { f(r) }) {
                    // Not saved: the screen stays, so the tap can be made again. Saved in part (a settled result): the store opens it again.
                    if (run !== r) {
                        failed = true
                        run = null
                    }
                    onFail()
                }
            } finally {
                busy = false
                render()
            }
        }
    }

    /** The run is saved before the screen changes (NFR-40). */
    private suspend fun save(plan: Plan, state: RunState, b: Board = board) {
        c.run.save(id.v, SavedRun(plan, state))
        board = b
        run = SavedRun(plan, state)
    }

    private suspend fun answered(plan: Plan, a: Answered) {
        noteSigns(c, a.notes, c.clock.now())
        save(plan, a.after, a.board)
    }

    fun begin() = step { (plan, state) ->
        save(plan, state)
        begun = true
    }

    /** Next on the last item settles the quiz; the run is saved, holding what it added, and then the best (F-188). */
    fun next() = step { (plan, state) ->
        withContext(NonCancellable) { // left by now, what it has begun is still saved to its end
            val now = c.clock.now()
            val settled = settleQuiz(plan, state, c.best.get(id.v), n, now)
            if (settled === state) {
                save(plan, advance(plan, state, RunEvent.Next, now))
            } else {
                save(plan, settled)
                c.best.save(id.v, bestOf(plan, settled, n))
                if (cameraAfterQuiz(plan, settled)) toCamera(plan, settled)
            }
        }
    }

    fun pick(index: Int) = step { (plan, state) -> answerPick(plan, state, index, c.clock.now())?.let { answered(plan, it) } }

    fun pick(side: MatchSide, index: Int) = step { (plan, state) ->
        val (b, done) = answerPair(plan, state, board, side, index, c.clock.now()) ?: return@step
        if (done != null) answered(plan, done) else board = b
    }

    /** Leaving during the run: every answer is already saved, so the next open resumes here. */
    fun close(nav: Nav) {
        stopCamera()
        nav.back()
    }

    override fun onCleared() = stopCamera()

    private fun stopCamera() {
        gone = true
        cameraRun.stop()
    }

    /** Leaving the result clears the run; one that cannot be cleared shows its result again the next time. */
    fun leave(nav: Nav) = step(onFail = nav::back) {
        stopCamera()
        c.run.clear(id.v)
        nav.back()
    }

    /** Continue on the result: the run is cleared, then the next stop opens in its place (FR-25). */
    fun onContinue(nav: Nav) = step {
        c.run.clear(id.v)
        val after = nextStop()
        nav.back()
        when (after?.kind) {
            StopKind.LESSON -> nav.lesson(LessonId(after.id))
            StopKind.FINAL -> nav.finalQuest(FinalQuestId(after.id))
            else -> Unit
        }
    }

    /** Try again: the same Challenge from its start screen; the best stays (FR-31). */
    fun again() = step {
        cameraRun.reset() // the camera is asked for again
        c.run.clear(id.v)
        run = fresh()
        board = Board(step = -1)
        begun = false
    }

    private fun nextStop() = topic?.let { tp -> cardStops(c.content, tp.card).let { s -> s.getOrNull(s.indexOfFirst { it.id == id.v } + 1) } }

    private fun render() {
        _view.value = build()
    }

    private fun build(): ChallengeView {
        val tp = topic ?: return ChallengeView.Missing
        if (failed) return StoreFailed
        val (plan, state) = run ?: return ChallengeView.Loading
        val l = text.lang.code
        val header = Header(
            typed = text.t(TextKeys.s10_challenge_of, Slots.name to tp.name[l]),
            run = Run.CHALLENGE,
            noCamera = plan.steps.none { it is Step.Camera },
            offline = !online,
            backup = Backup.ON_PHONE,
        )
        if (!begun) return ChallengeView.Start(ChallengeStartState(header, items = plan.steps.count { it is Step.Quiz }))
        cameraView(CameraViewArgs(cameraRun, c.content, plan, state, header.copy(cameraOff = !cameraRun.cameraOn), text, n))?.let { return it }
        val result = state.result
        if (result != null && (state.phase == Phase.DONE || (state.phase == Phase.RESULT && !cameraAfterQuiz(plan, state)))) {
            val r = runResult(plan, state, n)
            val cams = cameraItems(plan, state)
            val passed = cams.count { it.passed }
            val gate = gateOpen(r.correct, r.total, n)
            val status = challengeStatus(
                LessonFacts(
                    locked = false,
                    started = true,
                    quizPassed = gate,
                    signCheckPassed = cams.isNotEmpty() && passed == cams.size,
                    completed = gate && cams.all { it.passed || it.skipped },
                    cameraSigns = cams.size,
                )
            )
            val done = status == Status.COMPLETED || status == Status.MASTERED
            val after = nextStop()
            val name = when (after?.kind) {
                null -> null
                StopKind.LESSON -> c.content.lessons[LessonId(after.id)]?.name?.get(l)
                else -> text.t(TextKeys.s10_final)
            }
            return ChallengeView.Result(
                ChallengeResultState(
                    header = header,
                    result = if (status == Status.MASTERED) ChallengeOutcome.MASTERED else if (done) ChallengeOutcome.COMPLETED else ChallengeOutcome.NOT_COMPLETED,
                    quiz = Count(r.correct, r.total),
                    need = (0..r.total).firstOrNull { gateOpen(it, r.total, n) } ?: r.total,
                    camera = CameraItems(passed, cams.count { it.skipped }, cams.size),
                    points = result.pointsAdded.takeIf { it > 0 },
                    // A first completion opened the next stop (FR-25); a replay opened nothing new.
                    opened = name.takeIf { done && !result.again },
                    close = closeCall(r.correct, r.total, n),
                )
            )
        }
        if (state.phase == Phase.RESULT) return ChallengeView.Loading // on its way to the camera item
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> ChallengeView.WatchPick(q.state)
            is QuizScreen.Pairs -> ChallengeView.Match(q.state)
            null -> _view.value // an item just ended: its last screen stays until the next one is saved and begins
        }
    }
}
