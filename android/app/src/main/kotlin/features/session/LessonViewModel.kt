package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.core.LessonId
import ph.fslquest.core.NoteEvent
import ph.fslquest.core.QuizKind
import ph.fslquest.core.Sign
import ph.fslquest.core.SignId
import ph.fslquest.core.SignKind
import ph.fslquest.core.applyNote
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
import ph.fslquest.data.findSign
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

/** What the step on screen shows that the run does not keep: the option picked, and the Match board's pairs. */
private data class Board(val step: Int, val picked: Int? = null, val chosen: SignId? = null, val pairs: List<MatchPair> = emptyList())
private data class MatchPair(val sign: SignId, val meaning: SignId)

// shortcut: numbers.json matchPairs is 3 and the text has match.s1 to match.s3; add keys if it grows.
private val MATCH_KEYS = listOf(TextKeys.match_s1, TextKeys.match_s2, TextKeys.match_s3)

/** Two steps alike but for a question's signs: the same kind, the same sign card, as many options. */
private fun sameShape(a: Step, b: Step) = when (a) {
    is Step.Quiz -> b is Step.Quiz && a.item.kind == b.item.kind && a.item.options.size == b.item.options.size
    is Step.Sign -> a == b
    else -> a::class == b::class
}

private fun signsOf(p: Plan) = p.steps.flatMap {
    when (it) {
        Step.Note -> emptyList()
        is Step.Sign -> listOf(it.sign)
        is Step.Quiz -> it.item.options + it.item.sign
        is Step.Camera -> it.signs
    }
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
        val plan = buildPlan(Activity.LESSON, id.v, c.content, n, cameraSigns(c.content, c.kind), c.rng)
        if (row == null || !usable(row, plan)) {
            run = SavedRun(plan, startRun(plan, now))
            return
        }
        // At its result or summary the run was saved; its best may not have been (F-188). The merge is repeat-safe.
        if (row.state.phase == Phase.RESULT || row.state.phase == Phase.DONE) best = c.best.save(id.v, bestOf(row.plan, row.state, n))
        // A run at its summary is shown again as its summary, never resumed as a lesson; the saved plan is never built again.
        run = if (row.state.phase == Phase.DONE) row else SavedRun(row.plan, resumeRun(row.plan, row.state, now))
    }

    /** A stored row is outside input: it is used only when its plan has this lesson's shape (only the questions may differ),
     *  names signs the content has, answers each step once, and a result or summary holds its result. Else the lesson
     *  starts again. */
    private fun usable(row: SavedRun, plan: Plan): Boolean {
        val (p, s) = row
        return p.id == id.v && p.activity == Activity.LESSON && p.gateAfter == plan.gateAfter && p.steps.size == plan.steps.size &&
            p.steps.zip(plan.steps).all { (a, b) -> sameShape(a, b) } && signsOf(p).all { findSign(c.content, it) != null } &&
            s.answers.distinctBy { it.step }.size == s.answers.size &&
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

    private suspend fun note(sign: SignId, right: Boolean) {
        val old = c.notes.all().find { it.sign == sign }
        applyNote(old, sign, if (right) NoteEvent.RIGHT else NoteEvent.MISSED, c.clock.now())?.let { c.notes.save(it) }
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
        }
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

    fun pick(index: Int) = step { (plan, state) ->
        val q = (plan.steps.getOrNull(state.index) as? Step.Quiz)?.item
        if (q?.kind != QuizKind.WATCH_PICK || state.answers.any { it.step == state.index }) return@step
        val right = (q.options.getOrNull(index) ?: return@step) == q.sign
        val after = advance(plan, state, RunEvent.Answer(right), c.clock.now())
        note(q.sign, right)
        save(plan, after, Board(state.index, picked = index))
    }

    fun pick(side: MatchSide, index: Int) = step { (plan, state) ->
        val q = (plan.steps.getOrNull(state.index) as? Step.Quiz)?.item
        if (q?.kind != QuizKind.MATCH || state.answers.any { it.step == state.index }) return@step
        val b = if (board.step == state.index) board else Board(state.index)
        val signSide = side == MatchSide.SIGN
        val picked = (if (signSide) q.options else q.options.sortedBy { it.v }).getOrNull(index) ?: return@step
        if (b.pairs.any { (if (signSide) it.sign else it.meaning) == picked }) return@step // a pair is final
        if (signSide) {
            board = b.copy(chosen = picked)
            return@step
        }
        val done = Board(state.index, pairs = b.pairs + MatchPair(b.chosen ?: return@step, picked))
        if (done.pairs.size < q.options.size) {
            board = done
            return@step
        }
        // The board settles once (D5c). The engine counts a board right when every pair was right the first time, so it
        // hears each pair that missed, then every pair as matched.
        val now = c.clock.now()
        val misses = done.pairs.count { it.sign != it.meaning }
        var after = state
        for (right in List(misses) { false } + List(q.options.size) { true }) after = advance(plan, after, RunEvent.Answer(right), now)
        for (p in done.pairs) note(p.sign, p.sign == p.meaning)
        save(plan, after, done)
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
        // A quiz picture is a still letter's photo or another sign's video; a draft sign without one shows a stand-in.
        fun standIn(s: Sign): String? {
            val has = if (s.kind == SignKind.STILL_LETTER) s.media?.photo else s.media?.video
            return if (s.draft && has == null) text.t(TextKeys.s13_standin, Slots.sign to s.meaning[l]) else null
        }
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
                    box = standIn(s) ?: text.t(TextKeys.s13_media, Slots.n to count.n),
                    photo = s.kind == SignKind.STILL_LETTER,
                    also = s.also?.get(l),
                    howTo = Triple(howTo[0], howTo[1], howTo[2]),
                    mistake = s.mistake[l],
                )
                LessonView.Learn(LearnState(header(0), count, card, half = half))
            }
            is Step.Quiz -> {
                val q = at.item
                val count = Count(plan.steps.take(state.index).count { it is Step.Quiz } + 1, plan.steps.count { it is Step.Quiz })
                val answer = state.answers.find { it.step == state.index }
                val b = board.takeIf { it.step == state.index }
                val s = sign(q.sign)
                if (q.kind == QuizKind.WATCH_PICK) {
                    val right = q.options.indexOf(q.sign)
                    fun mark(i: Int) = when {
                        answer == null -> null
                        i == right -> if (answer.right) PickMark.RIGHT else PickMark.ANSWER
                        i == b?.picked -> PickMark.MISS
                        else -> null
                    }
                    LessonView.WatchPick(
                        WatchPickState(
                            header = header(1),
                            count = count,
                            options = q.options.mapIndexed { i, o -> PickOption(sign(o).meaning[l], mark(i)) },
                            result = answer?.let { PickResult(it.right, s.meaning[l]) },
                            box = standIn(s),
                            photo = s.kind == SignKind.STILL_LETTER,
                        )
                    )
                } else {
                    // shortcut: a board reopened after a restart has lost its pairs and shows every item as the board's
                    // answer; keep the pairs in the run if the pilot shows it matters (the website's same shortcut).
                    fun item(o: SignId, signSide: Boolean, label: String): MatchItem {
                        val p = b?.pairs?.find { (if (signSide) it.sign else it.meaning) == o }
                        val mark = when {
                            p != null -> if (p.sign == p.meaning) PairMark.RIGHT else PairMark.MISS
                            answer != null -> if (answer.right) PairMark.RIGHT else PairMark.MISS
                            else -> null
                        }
                        return MatchItem(label, mark, chosen = signSide && mark == null && b?.chosen == o)
                    }
                    LessonView.Match(
                        MatchState(
                            header = header(1),
                            count = count,
                            signs = q.options.mapIndexed { i, o -> item(o, true, standIn(sign(o)) ?: text.t(MATCH_KEYS[i])) },
                            meanings = q.options.sortedBy { it.v }.map { item(it, false, sign(it).meaning[l]) },
                            photo = s.kind == SignKind.STILL_LETTER,
                        )
                    )
                }
            }
            is Step.Camera, null -> LessonView.Loading // S2 has no camera step (the camera list is empty)
        }
    }
}
