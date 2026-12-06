package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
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

/** The screen a Challenge shows: the website's ChallengeView. */
sealed interface ChallengeView {
    data object Loading : ChallengeView
    data class Start(val state: ChallengeStartState) : ChallengeView
    data class WatchPick(val state: WatchPickState) : ChallengeView
    data class Match(val state: MatchState) : ChallengeView
    data class Result(val state: ChallengeResultState) : ChallengeView
    data object Missing : ChallengeView
}

/**
 * The Challenge state holder (S2-24; F-012, F-059, F-083; FR-31, FR-34, FR-35, FR-48, FR-128, NFR-40), the website's
 * createChallengeHolder: it plays a Challenge's saved run with core's engine as LessonViewModel does, saves the run
 * after every answer and merges its best result. The rules stay in core. A Challenge earns no badge.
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

    init {
        viewModelScope.launch {
            open()
            render()
            c.online.collect {
                online = it
                render()
            }
        }
    }

    private fun fresh(): SavedRun {
        val plan = buildPlan(Activity.CHALLENGE, id.v, c.content, n, camera, c.rng)
        return SavedRun(plan, startRun(plan, c.clock.now()))
    }

    private suspend fun open() {
        if (topic == null) return // an ID anyone can send in an intent: no row is written for it
        val row = c.run.get(id.v)
        val made = fresh()
        val atResult = row?.state?.phase == Phase.RESULT || row?.state?.phase == Phase.DONE
        // A stored row is used only when it fits this Challenge and a result holds its result. Else it starts again.
        if (row == null || !sameRun(row, made.plan, c.content) || (atResult && row.state.result == null)) {
            run = made
            return
        }
        // At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
        if (atResult) c.best.save(id.v, bestOf(row.plan, row.state, n))
        run = if (atResult) row else SavedRun(row.plan, resumeRun(row.plan, row.state, c.clock.now()))
        begun = true
    }

    private fun step(f: suspend (SavedRun) -> Unit) {
        val r = run ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                f(r)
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
        val now = c.clock.now()
        val settled = settleQuiz(plan, state, c.best.get(id.v), n, now)
        if (settled === state) {
            save(plan, advance(plan, state, RunEvent.Next, now))
        } else {
            save(plan, settled)
            c.best.save(id.v, bestOf(plan, settled, n))
        }
    }

    fun pick(index: Int) = step { (plan, state) -> answerPick(plan, state, index, c.clock.now())?.let { answered(plan, it) } }

    fun pick(side: MatchSide, index: Int) = step { (plan, state) ->
        val (b, done) = answerPair(plan, state, board, side, index, c.clock.now()) ?: return@step
        if (done != null) answered(plan, done) else board = b
    }

    /** Leaving during the run: every answer is already saved, so the next open resumes here. */
    fun close(nav: Nav) = nav.back()

    /** Leaving the result clears the run. */
    fun leave(nav: Nav) = step {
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
        val result = state.result
        if ((state.phase == Phase.RESULT || state.phase == Phase.DONE) && result != null) {
            val r = runResult(plan, state, n)
            val cams = plan.steps.indices.filter { plan.steps[it] is Step.Camera }.map { i -> state.answers.find { it.step == i } }
            val passed = cams.count { it?.right == true }
            val gate = gateOpen(r.correct, r.total, n)
            val status = challengeStatus(
                LessonFacts(
                    locked = false,
                    started = true,
                    quizPassed = gate,
                    signCheckPassed = cams.isNotEmpty() && passed == cams.size,
                    completed = gate && cams.all { it != null },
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
                    camera = CameraItems(passed, cams.count { it?.skipped == true }, cams.size),
                    points = result.pointsAdded.takeIf { it > 0 },
                    // A first completion opened the next stop (FR-25); a replay opened nothing new.
                    opened = name.takeIf { done && !result.again },
                    close = closeCall(r.correct, r.total, n),
                )
            )
        }
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> ChallengeView.WatchPick(q.state)
            is QuizScreen.Pairs -> ChallengeView.Match(q.state)
            null -> ChallengeView.Loading // a camera step: S3 adds its view
        }
    }
}
