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

/** The screen a Final Quest shows: the website's FinalQuestView. Its camera screens are [CameraView]'s. */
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
 * The Final Quest state holder (S2-24, S3-25a; F-012, F-022, F-083, F-217; FR-31, FR-36 to FR-38, FR-44, FR-58, FR-63,
 * FR-128, NFR-40), the website's createFinalQuestHolder: as ChallengeViewModel, with its camera items after the quiz, and
 * its result earns badges. Every S2 learner is a guest, so the result says the certificate needs an account.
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
    private var owed = false // the run is saved, but not yet all that its end earns: no result shows until then (FR-58)
    private var online = true
    private var busy = false // one event at a time: a second tap while a step saves is dropped
    private var failed = false // the store could not be read or written: [StoreFailed] shows
    private var gone = false // the run is left: no camera starts any more
    private var asked = -1 // the plan step of the camera item on screen

    /** The one owner of the camera in this run (F-222): its screens' events go straight to it. */
    val cameraRun = CameraRun(c.checker, n, Activity.FINAL, viewModelScope, c.stopCamera, ::onOutcome)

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
        val plan = buildPlan(Activity.FINAL, id.v, c.content, n, camera, c.rng)
        return SavedRun(plan, startRun(plan, c.clock.now()))
    }

    /** The badges a settled result earned, written once (FR-58, F-022). Reopened, they are the ones written at its settle
     *  time, so a run killed between its saves shows the same result (F-188). */
    private suspend fun reward(settled: RunState, reopened: Boolean) {
        val earned = awardBadges(c, camera, settled.savedAt)
        badges = if (reopened) c.badges.all().filter { it.at == settled.savedAt }.map { it.id } else earned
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
        if (card == null) return // an ID anyone can send in an intent: no row is written for it
        val row = c.run.get(id.v)
        val made = fresh()
        val atResult = row?.state?.phase == Phase.RESULT || row?.state?.phase == Phase.DONE
        // A stored row is used only when it fits this Final Quest (sameRun) and a camera item holds the quiz result before
        // it, without which no result could show. Else it starts again.
        if (row == null || !sameRun(row, made.plan, c.content) || (row.state.phase == Phase.CAMERA && row.state.result == null)) {
            run = made
            return
        }
        if (atResult) {
            // At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
            c.best.save(id.v, bestOf(row.plan, row.state, n))
            reward(row.state, reopened = true)
        }
        val now = c.clock.now()
        val state = if (atResult) row.state else pastPassedItems(row.plan, resumeRun(row.plan, row.state, now), now)
        if (row.state.phase == Phase.CAMERA && state.phase == Phase.DONE) { // its last item had passed: completed only as it reopens
            c.run.save(id.v, SavedRun(row.plan, state))
            c.best.save(id.v, bestOf(row.plan, state, n))
            reward(state, reopened = false)
        }
        run = SavedRun(row.plan, state)
        begun = true
        if (cameraAfterQuiz(row.plan, state)) toCamera(row.plan, state) else beginCamera() // the permission screen shows again
    }

    /** At a camera item: its first screen. Never once the run is left (FR-54). */
    private fun beginCamera() {
        val (plan, state) = run ?: return
        val at = plan.steps.getOrNull(state.index)
        if (state.phase != Phase.CAMERA || at !is Step.Camera || gone) return
        asked = state.index
        cameraRun.begin(at.signs)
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
            withContext(NonCancellable) { saveOutcome(o) } // left by now, it is still saved to its end (FR-58)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (o != CameraOutcome.ItemOver) throw e
            cameraRun.reset() // the camera never comes back on by itself: it is asked for again (FR-54)
        }
        if (o == CameraOutcome.ItemOver) {
            owed = false
            beginCamera()
            render()
        }
    }

    private suspend fun saveOutcome(o: CameraOutcome) {
        val (plan, state) = run ?: return
        // A third miss saves the run at the next item first: a Skip tapped before its best row is saved is still for the
        // item on screen, so it never skips a sign the learner has not seen (FR-45).
        val after = if (state.index == asked) afterOutcome(plan, state, o, c.clock.now()) else state
        if (after !== state) save(plan, after)
        val note = outcomeNote(o)
        val sign = (o as? CameraOutcome.Passed)?.sign ?: (o as? CameraOutcome.Missed)?.sign
        if (note != null && sign != null) noteCameraSign(c, sign, note, c.clock.now())
        c.best.save(id.v, bestOf(plan, after, n))
        if (o == CameraOutcome.ItemOver && after.phase == Phase.DONE) { // the badges of the quiz result stay, the new ones are added
            val earlier = badges
            reward(after, reopened = false)
            badges = earlier + badges
        }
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
                owed = false
                render()
            }
        }
    }

    /** The run is saved before the screen changes (NFR-40). */
    private suspend fun save(plan: Plan, state: RunState, b: Board = board) {
        c.run.save(id.v, SavedRun(plan, state))
        board = b
        run = SavedRun(plan, state)
        owed = true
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
        withContext(NonCancellable) { // left by now, what it has begun is still saved to its end
            val now = c.clock.now()
            val settled = settleQuiz(plan, state, c.best.get(id.v), n, now)
            if (settled === state) {
                save(plan, advance(plan, state, RunEvent.Next, now))
            } else {
                save(plan, settled)
                c.best.save(id.v, bestOf(plan, settled, n))
                reward(settled, reopened = false)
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

    /** "See certificate": the run is cleared, then the certificate door of this card opens in its place (FR-63). */
    fun onCertificate(nav: Nav) = step {
        c.run.clear(id.v)
        nav.back()
        card?.let { nav.certificate(it.id) }
    }

    /** Try again: the same Final Quest from its start screen; the best stays (FR-31). */
    fun again() = step {
        cameraRun.reset() // the camera is asked for again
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
        if (failed) return StoreFailed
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
            val name = COURSE_NAMES.getOrElse(CARDS.indexOf(k.id)) { TextKeys.s10_final }
            return FinalQuestView.Start(FinalQuestStartState(header, card = name, items = items, pass = need, guest = true, accounts = c.accounts))
        }
        // An item not passed is already behind the run: its screen counts the item that was missed.
        val shown = if (cameraRun.screen.value is CameraScreen.NotPassed) state.copy(index = state.index - 1) else state
        cameraView(CameraViewArgs(cameraRun, c.content, plan, shown, header.copy(cameraOff = !cameraRun.cameraOn), text, n))?.let { return it }
        val result = state.result
        if (result != null && (state.phase == Phase.DONE || (state.phase == Phase.RESULT && !cameraAfterQuiz(plan, state)))) {
            if (owed) return _view.value // the last screen stays
            val r = runResult(plan, state, n)
            // A camera item counts as an item; a skipped one is not right (FR-38).
            val cams = cameraItems(plan, state)
            val right = r.correct + cams.count { it.passed }
            return FinalQuestView.Result(
                FinalQuestResultState(
                    header = header,
                    passed = finalQuestPassed(right, items, n),
                    items = Count(right, items),
                    need = need,
                    skipped = cams.count { it.skipped }.takeIf { it > 0 },
                    points = result.pointsAdded.takeIf { it > 0 },
                    badges = badgeWords(badges, text),
                    guest = true,
                )
            )
        }
        if (state.phase == Phase.RESULT) return FinalQuestView.Loading // on its way to the camera item
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> FinalQuestView.WatchPick(q.state)
            is QuizScreen.Pairs -> FinalQuestView.Match(q.state)
            null -> _view.value // an item just ended: its last screen stays until the next one is saved and begins
        }
    }
}
