package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.fslquest.app.AppContainer
import ph.fslquest.app.tried
import ph.fslquest.core.CARDS
import ph.fslquest.core.CardId
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.cardUnlocked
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
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.LessonFacts
import ph.fslquest.core.rules.Status
import ph.fslquest.core.rules.gateOpen
import ph.fslquest.core.rules.lessonStatus
import ph.fslquest.data.Lang
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.data.findLesson
import ph.fslquest.ui.MatchSide

/** The screen a lesson shows: the website's LessonView, its events being the holder's functions. Its camera screens are
 *  [CameraView]'s. */
sealed interface LessonView {
    data object Loading : LessonView
    data class Intro(val state: LessonIntroState) : LessonView
    data class Learn(val state: LearnState) : LessonView
    data class WatchPick(val state: WatchPickState) : LessonView
    data class Match(val state: MatchState) : LessonView
    data class QuizResult(val state: QuizResultState) : LessonView
    data class Skipped(val state: SkippedState) : LessonView
    data class Summary(val state: LessonSummaryState) : LessonView
    data object Missing : LessonView
}

/**
 * The lesson state holder (S2-15b; F-010, F-012, F-187, F-188; NFR-40), the website's createLessonHolder: it plays a
 * lesson's saved run with core's engine, saves the run after every step and gives the screen to draw, with ready words.
 * The rules stay in core. A lesson left during a save is still saved to its end, so its badges are never late (FR-58).
 * [left] turns true when the lesson is left; the navigation graph then goes back.
 */
class LessonViewModel(private val c: AppContainer, private val id: LessonId, private val text: Text = c.text) : ViewModel() {
    private val n = c.numbers
    private val _view = MutableStateFlow<LessonView>(LessonView.Loading)
    val view: StateFlow<LessonView> = _view
    private val _left = MutableStateFlow(false)
    val left: StateFlow<Boolean> = _left

    private var missing = false
    private var run: SavedRun? = null
    private var best: Best? = null // the merged best, from the quiz result on
    private var board = Board(step = -1)
    private var half = false
    private var online = true
    private var busy = false // one event at a time: a second tap while a step saves is dropped
    private var failed = false // the store could not be read or written: [StoreFailed] shows
    private val camera = cameraSigns(c.content, c.kind)
    private var badges: List<String> = emptyList() // what this run earned (FR-58, F-022)
    private var cardsOpened: List<CardId> = emptyList() // the course cards this run opened (FR-59, F-061)
    private var owed = false // the run is saved, but not yet all that its end earns: no result shows until then (FR-58)
    private var skippedShown = false // "Skip for now" ended the lesson: SCR-23 comes before the summary

    /** The one owner of the camera in this lesson (F-222): its screens' events go straight to it. */
    val cameraRun = CameraRun(c.checker, n, Activity.LESSON, viewModelScope, c.stopCamera, ::onOutcome)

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

    private suspend fun load() {
        failed = !tried { withContext(NonCancellable) { open() } }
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
        if (findLesson(c.content, id) == null) {
            missing = true // an ID anyone can send in an intent: no row is written for it
            return
        }
        val row = c.run.get(id.v)
        val now = c.clock.now()
        val plan = buildPlan(Activity.LESSON, id.v, c.content, n, camera, c.rng)
        if (row == null || !sameRun(row, plan, c.content)) {
            run = SavedRun(plan, startRun(plan, now))
            return
        }
        // From its result on the run was saved; its best may not have been (F-188). The merge is repeat-safe.
        if (row.state.phase == Phase.RESULT || row.state.phase == Phase.CAMERA || row.state.phase == Phase.DONE) best = c.best.save(id.v, bestOf(row.plan, row.state, n))
        if (row.state.phase == Phase.RESULT) reward(row.state, reopened = true) // the summary is not shown yet: its rewards are rebuilt
        if (row.state.phase == Phase.DONE) { // its badges may not have been saved, as its best; only a summary never seen names its cards
            val unseen = c.unseenSummaries[id]
            reward(row.state, reopened = unseen != null)
            if (unseen == null) cardsOpened = emptyList() else badges = (unseen + badges).distinct()
        }
        // A run at its summary is shown again as its summary, never resumed as a lesson; the saved plan is never built again.
        val again = if (row.state.phase == Phase.DONE) row else SavedRun(row.plan, pastPassed(row.plan, resumeRun(row.plan, row.state, now), now))
        // Completed only as it reopens: its rewards are given now, then the run is saved as done, so they are named once (FR-59).
        if (row.state.phase == Phase.CAMERA && again.state.phase == Phase.DONE) {
            val earlier = badges // written by a try whose run could not be saved
            reward(again.state, reopened = false)
            badges = earlier + badges
            c.unseenSummaries[id] = badges
            c.run.save(id.v, again)
        }
        run = again // only now: nothing can be tapped on a run that is still being saved
        beginCamera()
    }

    /** Closed on a passed screen: that item is over, so the lesson opens at the next one or at its summary (F-234). */
    private fun pastPassed(plan: Plan, state: RunState, now: String): RunState {
        var at = state
        while (at.phase == Phase.CAMERA) {
            val moved = advance(plan, at, RunEvent.Next, now)
            if (moved == at) break
            at = moved
        }
        return at
    }

    /** At a camera step: its item, on the permission screen the first time. Never once the lesson is left (FR-54). */
    private fun beginCamera() {
        val (plan, state) = run ?: return
        val at = plan.steps.getOrNull(state.index)
        if (at is Step.Camera && !_left.value) cameraRun.begin(at.signs)
    }

    /** A camera answer: the run, the sign's note and the best row (a skip or a pass completes the lesson even if the app
     *  closes next) are saved before the next screen shows (NFR-40). An item that is over leads to the next one or ends the lesson. */
    private suspend fun onOutcome(o: CameraOutcome) {
        try {
            withContext(NonCancellable) { saveOutcome(o) }
        } finally {
            if (o == CameraOutcome.ItemOver) owed = false // also when a save failed: it never holds the summary back
        }
        if (o == CameraOutcome.ItemOver) {
            beginCamera()
            render()
        }
    }

    private suspend fun saveOutcome(o: CameraOutcome) {
        val (plan, state) = run ?: return
        val after = afterOutcome(plan, state, o, c.clock.now())
        if (after !== state) {
            save(plan, after)
            if (after.phase == Phase.DONE && after.answers.any { it.skipped }) skippedShown = true
        }
        val note = outcomeNote(o)
        val sign = (o as? CameraOutcome.Passed)?.sign ?: (o as? CameraOutcome.Missed)?.sign
        if (note != null && sign != null) noteCameraSign(c, sign, note, c.clock.now())
        best = c.best.save(id.v, bestOf(plan, after, n))
        if (o == CameraOutcome.ItemOver && after.phase == Phase.DONE) { // completed only now: the quiz result's badges stay, the new ones are added
            val earlier = badges
            reward(after, reopened = false)
            badges = earlier + badges
        }
    }

    /** Continue on the skipped screen: the summary. */
    fun continueAfterSkipped() {
        skippedShown = false
        render()
    }

    private fun step(f: suspend (SavedRun) -> Unit) {
        val r = run ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                // Not saved: the screen stays, so the tap can be made again. Saved in part (a settled result): the store opens it again.
                if (!tried { withContext(NonCancellable) { f(r) } } && run !== r) {
                    failed = true
                    run = null
                }
            } finally {
                busy = false
                owed = false
                render()
            }
        }
    }

    /** The run is saved before the screen changes (NFR-40): the view is drawn again only when the step's work is done. */
    private suspend fun save(plan: Plan, state: RunState, b: Board = board) {
        if (state.phase == Phase.DONE) c.unseenSummaries[id] = badges
        c.run.save(id.v, SavedRun(plan, state))
        board = b
        run = SavedRun(plan, state)
        owed = true
    }

    /** An answer: the signs' notes, then the run is saved before the screen changes. */
    private suspend fun answered(plan: Plan, a: Answered) {
        noteSigns(c, a.notes, c.clock.now())
        save(plan, a.after, a.board)
    }

    /** Settles the quiz first; at the result the run is saved, holding what it added, and then the best (F-188). */
    fun next() = step { (plan, state) ->
        val now = c.clock.now()
        val settled = settleQuiz(plan, state, c.best.get(id.v), n, now)
        if (settled === state) {
            save(plan, advance(plan, state, RunEvent.Next, now))
            beginCamera()
        } else {
            save(plan, settled)
            best = c.best.save(id.v, bestOf(plan, settled, n))
            reward(settled, reopened = false)
        }
    }

    /** What a settled result earned: the badges it wrote, and on a first completion the cards it opened. Reopened at its
     *  result, the same from the stored rows (F-188): the badges written at its settle time. Writing badges is repeat-safe. */
    private suspend fun reward(settled: RunState, reopened: Boolean) {
        val at = settled.savedAt
        val earned = awardBadges(c, camera, at)
        val all = c.best.all()
        // The cards are worked out after the last camera step too, so a lesson completed by a skip or a pass opens its cards (FR-59);
        // the row from before this run is taken out (without), so the first completion is seen.
        val without = all - id.v
        badges = if (reopened) c.badges.all().filter { it.at == at }.map { it.id } else earned
        cardsOpened = if (settled.result?.again == true) emptyList()
        else CARDS.filter { !cardUnlocked(it, without, c.content, n) && cardUnlocked(it, all, c.content, n) }
    }

    fun back() = step { (plan, state) -> save(plan, advance(plan, state, RunEvent.Back, c.clock.now())) }

    /** At a failed quiz result: the quiz again. */
    fun retry() = next()

    /** At a failed quiz result: the sign cards again. */
    fun review() = back()

    /** Every step is already saved, so the next open resumes here. */
    fun close() {
        cameraRun.stop()
        _left.value = true
    }

    override fun onCleared() = close()

    fun half() {
        half = !half
        render()
    }

    fun pick(index: Int) = step { (plan, state) -> answerPick(plan, state, index, c.clock.now())?.let { answered(plan, it) } }

    fun pick(side: MatchSide, index: Int) = step { (plan, state) ->
        val (b, done) = answerPair(plan, state, board, side, index, c.clock.now()) ?: return@step
        if (done != null) answered(plan, done) else board = b
    }

    /** Continue on the summary: the run is cleared, then the lesson is left. */
    fun continueAfterSummary() = step {
        c.run.clear(id.v)
        _left.value = true
    }

    private fun render() {
        _view.value = build()
        if (_view.value is LessonView.Summary && !_left.value) c.unseenSummaries -= id
    }

    private fun build(): LessonView {
        if (missing) return LessonView.Missing
        if (failed) return StoreFailed
        val lesson = findLesson(c.content, id)
        val (plan, state) = run ?: return LessonView.Loading
        if (lesson == null) return LessonView.Loading
        val l = text.lang.code
        fun sign(s: SignId) = c.content.signs.getValue(s) // the row was checked against the content when it opened
        fun header(part: Int) = Header(typed = lesson.name[l], part = part, offline = !online, noCamera = plan.steps.none { it is Step.Camera })
        val result = state.result
        val topic = c.content.topics[lesson.topic]
        val place = topic?.lessons?.indexOf(id) ?: -1

        cameraView(CameraViewArgs(cameraRun, c.content, plan, state, header(2).copy(cameraOff = !cameraRun.cameraOn), text, n))?.let { return it }
        if (skippedShown) return LessonView.Skipped(SkippedState(header(2), place + 1))
        if (state.phase == Phase.DONE && result != null) {
            if (owed) return _view.value // the last screen stays
            val after = topic?.lessons?.getOrNull(place + 1)?.let { findLesson(c.content, it) }
            val b = best
            val mastered = b != null && lessonStatus(LessonFacts(false, true, b.quizPassed, b.signCheckPassed, b.completed, lesson.signs.count { it in camera })) == Status.MASTERED
            return LessonView.Summary(
                LessonSummaryState(
                    header = header(1),
                    lesson = place + 1,
                    stars = b?.stars ?: result.stars,
                    next = after?.name?.get(l) ?: text.t(TextKeys.s24c_challenge, Slots.topic to (topic?.name?.get(l) ?: "")),
                    again = result.again,
                    mastered = mastered,
                    points = result.pointsAdded.takeIf { it > 0 },
                    opened = !result.again,
                    badges = badgeWords(badges, text),
                    cardsOpened = cardsOpened.mapNotNull { c.content.cards[it]?.name?.get(l) },
                )
            )
        }
        if (state.phase == Phase.RESULT && result != null) {
            val r = runResult(plan, state, n)
            val need = (0..r.total).firstOrNull { gateOpen(it, r.total, n) } ?: r.total
            val passed = if (result.passed) QuizPassed(result.stars, result.pointsAdded.takeIf { it > 0 }) else null
            return LessonView.QuizResult(QuizResultState(header(1), r.correct, r.total, need, passed))
        }
        return when (val at = plan.steps.getOrNull(state.index)) {
            Step.Note -> LessonView.Intro(LessonIntroState(header(0), lesson.intro?.note?.get(l)))
            is Step.Sign -> {
                val s = sign(at.sign)
                val count = Count(plan.steps.take(state.index).count { it is Step.Sign } + 1, plan.steps.count { it is Step.Sign })
                val others = Lang.entries.filter { it.code != l }.map { s.meaning[it.code] }
                val howTo = s.howTo.map { it[l] }
                val photo = isPhoto(s, forQuiz = false)
                val card = LearnSign(
                    id = s.id,
                    word = s.meaning[l],
                    others = others[0] to others[1],
                    box = standIn(s, text, forQuiz = false)
                        ?: if (photo) text.t(TextKeys.s12_photo, Slots.sign to s.meaning[l]) else text.t(TextKeys.s13_media, Slots.n to count.n),
                    photo = photo,
                    photoPath = photoOf(s, forQuiz = false),
                    also = s.also?.get(l),
                    howTo = Triple(howTo[0], howTo[1], howTo[2]),
                    mistake = s.mistake[l],
                )
                LessonView.Learn(LearnState(header(0), count, card, half = half && !photo))
            }
            is Step.Quiz -> when (val q = quizView(c.content, plan, state, board, header(1), text)) {
                is QuizScreen.Pick -> LessonView.WatchPick(q.state)
                is QuizScreen.Pairs -> LessonView.Match(q.state)
                null -> LessonView.Loading
            }
            is Step.Camera -> _view.value // an item just ended: its last screen stays until the next one is saved and begins
            null -> LessonView.Loading
        }
    }
}
