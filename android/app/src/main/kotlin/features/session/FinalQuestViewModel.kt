package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
import ph.fslquest.core.CARDS
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.cameraSigns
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
import ph.fslquest.core.finalQuestPassed
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MatchSide

/** The screen a Final Quest shows: the website's FinalQuestView. */
sealed interface FinalQuestView {
    data object Loading : FinalQuestView
    data class Start(val state: FinalQuestStartState) : FinalQuestView
    data class WatchPick(val state: WatchPickState) : FinalQuestView
    data class Match(val state: MatchState) : FinalQuestView
    data class Result(val state: FinalQuestResultState) : FinalQuestView
    data object Missing : FinalQuestView
}

// The course names in the order of core's CARDS (alphabet, everyday, school, health).
private val COURSE_NAMES = listOf(TextKeys.course_alphabet, TextKeys.course_everyday, TextKeys.course_school, TextKeys.course_health)

/**
 * The Final Quest state holder (S2-24; F-012, F-022, F-083; FR-31, FR-36 to FR-38, FR-58, FR-63, FR-128, NFR-40), the
 * website's createFinalQuestHolder: as ChallengeViewModel, and its result earns badges. Every S2 learner is a guest, so
 * the result says the certificate needs an account.
 */
class FinalQuestViewModel(private val c: AppContainer, private val id: FinalQuestId, private val text: Text = c.text) : ViewModel() {
    private val n = c.numbers
    private val camera = cameraSigns(c.content, c.kind)
    private val card = c.content.cards.values.find { it.finalQuest.id == id }
    private val _view = MutableStateFlow<FinalQuestView>(FinalQuestView.Loading)
    val view: StateFlow<FinalQuestView> = _view

    private var run: SavedRun? = null
    private var begun = false // past the start screen
    private var board = Board(step = -1)
    private var badges: List<String> = emptyList() // what this result earned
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
        val plan = buildPlan(Activity.FINAL, id.v, c.content, n, camera, c.rng)
        return SavedRun(plan, startRun(plan, c.clock.now()))
    }

    /** The badges a settled result earned, written once (FR-58, F-022). Reopened, they are the ones written at its settle
     *  time, so a run killed between its saves shows the same result (F-188). */
    private suspend fun reward(settled: RunState, reopened: Boolean) {
        val earned = awardBadges(c, camera, settled.savedAt)
        badges = if (reopened) c.badges.all().filter { it.at == settled.savedAt }.map { it.id } else earned
    }

    private suspend fun open() {
        if (card == null) return // an ID anyone can send in an intent: no row is written for it
        val row = c.run.get(id.v)
        val made = fresh()
        val atResult = row?.state?.phase == Phase.RESULT || row?.state?.phase == Phase.DONE
        // A stored row is used only when it fits this Final Quest and a result holds its result. Else it starts again.
        if (row == null || !sameRun(row, made.plan, c.content) || (atResult && row.state.result == null)) {
            run = made
            return
        }
        if (atResult) {
            // At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
            c.best.save(id.v, bestOf(row.plan, row.state, n))
            reward(row.state, reopened = true)
        }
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

    /** Next on the last item settles the quiz; the run is saved, holding what it added, then the best, then the badges. */
    fun next() = step { (plan, state) ->
        val now = c.clock.now()
        val settled = settleQuiz(plan, state, c.best.get(id.v), n, now)
        if (settled === state) {
            save(plan, advance(plan, state, RunEvent.Next, now))
        } else {
            save(plan, settled)
            c.best.save(id.v, bestOf(plan, settled, n))
            reward(settled, reopened = false)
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

    /** "See certificate": the run is cleared, then the certificate door of this card opens in its place (FR-63). */
    fun onCertificate(nav: Nav) = step {
        c.run.clear(id.v)
        nav.back()
        card?.let { nav.certificate(it.id) }
    }

    /** Try again: the same Final Quest from its start screen; the best stays (FR-31). */
    fun again() = step {
        c.run.clear(id.v)
        run = fresh()
        board = Board(step = -1)
        badges = emptyList()
        begun = false
    }

    private fun render() {
        _view.value = build()
    }

    private fun build(): FinalQuestView {
        val k = card ?: return FinalQuestView.Missing
        val (plan, state) = run ?: return FinalQuestView.Loading
        val l = text.lang.code
        val header = Header(
            typed = "${text.t(TextKeys.s10_final)} · ${k.name[l]}",
            run = Run.FINAL,
            noCamera = plan.steps.none { it is Step.Camera },
            offline = !online,
            backup = Backup.ON_PHONE,
        )
        val items = plan.steps.count { it is Step.Quiz || it is Step.Camera }
        val need = (0..items).firstOrNull { finalQuestPassed(it, items, n) } ?: items
        if (!begun) {
            // A guest is told now that the certificate needs an account (FR-63); S2 has no account, so always a guest.
            val name = COURSE_NAMES[CARDS.indexOf(k.id)]
            return FinalQuestView.Start(FinalQuestStartState(header, card = name, items = items, pass = need, guest = true, accounts = c.accounts))
        }
        val result = state.result
        if ((state.phase == Phase.RESULT || state.phase == Phase.DONE) && result != null) {
            val r = runResult(plan, state, n)
            // A camera item counts as an item; a skipped one is not right (FR-38).
            val cams = plan.steps.indices.filter { plan.steps[it] is Step.Camera }.map { i -> state.answers.find { it.step == i } }
            val right = r.correct + cams.count { it?.right == true }
            return FinalQuestView.Result(
                FinalQuestResultState(
                    header = header,
                    passed = finalQuestPassed(right, items, n),
                    items = Count(right, items),
                    need = need,
                    skipped = cams.count { it?.skipped == true }.takeIf { it > 0 },
                    points = result.pointsAdded.takeIf { it > 0 },
                    badges = badgeWords(badges, text),
                    guest = true,
                )
            )
        }
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> FinalQuestView.WatchPick(q.state)
            is QuizScreen.Pairs -> FinalQuestView.Match(q.state)
            null -> FinalQuestView.Loading // a camera step: S3 adds its view
        }
    }
}
