package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.core.CARDS
import ph.fslquest.core.CardId
import ph.fslquest.core.LessonId
import ph.fslquest.core.SignId
import ph.fslquest.core.SignKind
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

/** The screen a lesson shows: the website's LessonView, its events being the holder's functions. */
sealed interface LessonView {
    data object Loading : LessonView
    data class Intro(val state: LessonIntroState) : LessonView
    data class Learn(val state: LearnState) : LessonView
    data class WatchPick(val state: WatchPickState) : LessonView
    data class Match(val state: MatchState) : LessonView
    data class QuizResult(val state: QuizResultState) : LessonView
    data class Summary(val state: LessonSummaryState) : LessonView
    data object Missing : LessonView
}

/**
 * The lesson state holder (S2-15b; F-010, F-012, F-187, F-188; NFR-40), the website's createLessonHolder: it plays a
 * lesson's saved run with core's engine, saves the run after every step and gives the screen to draw, with ready words.
 * The rules stay in core. [left] turns true when the lesson is left; the navigation graph then goes back.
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
    private val camera = cameraSigns(c.content, c.kind)
    private var badges: List<String> = emptyList() // what this run earned (FR-58, F-022)
    private var cardsOpened: List<CardId> = emptyList() // the course cards this run opened (FR-59, F-061)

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

    private suspend fun open() {
        if (findLesson(c.content, id) == null) {
            missing = true // an ID anyone can send in an intent: no row is written for it
            return
        }
        val row = c.run.get(id.v)
        val now = c.clock.now()
        val plan = buildPlan(Activity.LESSON, id.v, c.content, n, camera, c.rng)
        if (row == null || !usable(row, plan)) {
            run = SavedRun(plan, startRun(plan, now))
            return
        }
        // At its result or summary the run was saved; its best may not have been (F-188). The merge is repeat-safe.
        if (row.state.phase == Phase.RESULT || row.state.phase == Phase.DONE) best = c.best.save(id.v, bestOf(row.plan, row.state, n))
        if (row.state.phase == Phase.RESULT) reward(row.state, reopened = true) // the summary is not shown yet: its rewards are rebuilt
        // A run at its summary is shown again as its summary, never resumed as a lesson; the saved plan is never built again.
        run = if (row.state.phase == Phase.DONE) row else SavedRun(row.plan, resumeRun(row.plan, row.state, now))
    }

    /** A stored row is outside input: it is used only when its plan has this lesson's shape (only the questions may differ),
     *  names signs the content has, answers each step once, and a result or summary holds its result. Else the lesson
     *  starts again. */
    private fun usable(row: SavedRun, plan: Plan): Boolean {
        val (p, s) = row
        return sameRun(row, plan, c.content) &&
            when (s.phase) {
                Phase.DONE -> s.result?.passed == true && s.index == plan.steps.size
                Phase.RESULT -> s.result != null && s.index == plan.gateAfter
                else -> true
            }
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

    /** The run is saved before the screen changes (NFR-40): the view is drawn again only when the step's work is done. */
    private suspend fun save(plan: Plan, state: RunState, b: Board = board) {
        c.run.save(id.v, SavedRun(plan, state))
        board = b
        run = SavedRun(plan, state)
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
        // shortcut: on a first completion the row had no stars before (no camera step in S2); keep the best from before the
        // run when camera steps can leave a lesson passed but not completed (S3).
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
        _left.value = true
    }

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
    }

    private fun build(): LessonView {
        if (missing) return LessonView.Missing
        val lesson = findLesson(c.content, id)
        val (plan, state) = run ?: return LessonView.Loading
        if (lesson == null) return LessonView.Loading
        val l = text.lang.code
        fun sign(s: SignId) = c.content.signs.getValue(s) // the row was checked against the content when it opened
        fun header(part: Int) = Header(typed = lesson.name[l], part = part, offline = !online, noCamera = plan.steps.none { it is Step.Camera })
        val result = state.result

        if (state.phase == Phase.DONE && result != null) {
            val topic = c.content.topics[lesson.topic]
            val place = topic?.lessons?.indexOf(id) ?: -1
            val after = topic?.lessons?.getOrNull(place + 1)?.let { findLesson(c.content, it) }
            val b = best
            val mastered = b != null && lessonStatus(LessonFacts(false, true, b.quizPassed, false, b.completed, 0)) == Status.MASTERED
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
                val card = LearnSign(
                    id = s.id,
                    word = s.meaning[l],
                    others = others[0] to others[1],
                    box = standIn(s, text) ?: text.t(TextKeys.s13_media, Slots.n to count.n),
                    photo = s.kind == SignKind.STILL_LETTER,
                    also = s.also?.get(l),
                    howTo = Triple(howTo[0], howTo[1], howTo[2]),
                    mistake = s.mistake[l],
                )
                LessonView.Learn(LearnState(header(0), count, card, half = half))
            }
            is Step.Quiz -> when (val q = quizView(c.content, plan, state, board, header(1), text)) {
                is QuizScreen.Pick -> LessonView.WatchPick(q.state)
                is QuizScreen.Pairs -> LessonView.Match(q.state)
                null -> LessonView.Loading
            }
            is Step.Camera, null -> LessonView.Loading // S2 has no camera step (the camera list is empty)
        }
    }
}
