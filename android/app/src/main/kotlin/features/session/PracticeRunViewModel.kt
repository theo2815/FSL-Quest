package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.runResult
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.mistakeSet
import ph.fslquest.core.practiceInput
import ph.fslquest.core.practiceLessons
import ph.fslquest.core.practiceSigns
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MatchSide

/** The screen a practice set shows: the website's PracticeRunView. [Refused]: a locked or unknown lesson, back to Practice. */
sealed interface PracticeRunView {
    data object Loading : PracticeRunView
    data object Empty : PracticeRunView
    data object Refused : PracticeRunView
    data class WatchPick(val state: WatchPickState) : PracticeRunView
    data class Match(val state: MatchState) : PracticeRunView
    data class End(val state: QuizResultState) : PracticeRunView
}

/**
 * The practice run state holder (S2-26; F-037, F-048, F-183, F-187; FR-66 to FR-69), the website's
 * createPracticeRunHolder: it plays one practice set with core's engine. A set is never saved and never writes a best
 * row: closing it and coming back starts a new set, and a saved lesson run stays as it was. Each answer updates the
 * sign's note, so a miss joins "Review my mistakes" and a right answer takes the sign out.
 */
class PracticeRunViewModel(private val c: AppContainer, private val kind: PracticeKind, private val lessonId: LessonId?, private val text: Text = c.text) :
    ViewModel() {
    private val n = c.numbers
    private val _view = MutableStateFlow<PracticeRunView>(PracticeRunView.Loading)
    val view: StateFlow<PracticeRunView> = _view

    private var run: SavedRun? = null // in memory only (F-187)
    private var board = Board(step = -1)
    private var end: PracticeEnd? = null
    private var empty = false
    private var refused = false
    private var before: List<SignId> = emptyList() // "Review my mistakes" when the set began
    private var inLessons: Set<SignId> = emptySet()
    private var online = true
    private var busy = false // one event at a time: a second tap while a note saves is dropped

    init {
        viewModelScope.launch {
            start()
            render()
            c.online.collect {
                online = it
                render()
            }
        }
    }

    // A stored note is outside input: one whose sign is in no lesson takes no place in the mistakes.
    private suspend fun knownNotes() = c.notes.all().filter { it.sign in inLessons }

    private suspend fun start() {
        val best = c.best.all()
        val (lessons, unlocked) = practiceInput(c.content, best, n)
        // lessonId comes from the address: a lesson that is locked or unknown writes nothing.
        if (kind == PracticeKind.LESSON && practiceLessons(lessons, unlocked, best).none { it.id == lessonId }) {
            refused = true
            return
        }
        inLessons = lessons.values.flatten().toSet()
        val notes = knownNotes()
        before = mistakeSet(notes, n)
        val signs = practiceSigns(kind, lessonId, lessons, unlocked, notes, n, c.rng)
        val plan = buildPlan(Activity.PRACTICE, kind.name.lowercase(), c.content, n, cameraSigns(c.content, c.kind), c.rng, signs)
        if (plan.steps.isEmpty()) empty = true else run = SavedRun(plan, startRun(plan, c.clock.now()))
    }

    private fun step(f: suspend (SavedRun) -> Unit) {
        val r = run ?: return
        if (busy || end != null) return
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

    private suspend fun answered(plan: Plan, a: Answered) {
        noteSigns(c, a.notes, c.clock.now())
        board = a.board
        run = SavedRun(plan, a.after)
    }

    /** Next on the last question ends the set: settleQuiz is how the engine says it was the last one. */
    fun next() = step { (plan, state) ->
        val now = c.clock.now()
        val settled = settleQuiz(plan, state, null, n, now)
        if (settled === state) {
            run = SavedRun(plan, advance(plan, state, RunEvent.Next, now))
        } else {
            val after = mistakeSet(knownNotes(), n)
            end = PracticeEnd(cleared = before.count { it !in after }, left = after.size)
            run = SavedRun(plan, settled)
        }
    }

    fun pick(index: Int) = step { (plan, state) -> answerPick(plan, state, index, c.clock.now())?.let { answered(plan, it) } }

    fun pick(side: MatchSide, index: Int) = step { (plan, state) ->
        val (b, done) = answerPair(plan, state, board, side, index, c.clock.now()) ?: return@step
        if (done != null) answered(plan, done) else board = b
    }

    private fun render() {
        _view.value = build()
    }

    private fun build(): PracticeRunView {
        if (refused) return PracticeRunView.Refused
        if (empty) return PracticeRunView.Empty
        val (plan, state) = run ?: return PracticeRunView.Loading
        val header = Header(
            title = when (kind) {
                PracticeKind.MISTAKES -> TextKeys.s31b_review
                PracticeKind.SHUFFLE -> TextKeys.s36_shuffle
                PracticeKind.LESSON -> null
            },
            typed = lessonId?.takeIf { kind == PracticeKind.LESSON }?.let { c.content.lessons[it]?.name?.get(text.lang.code) },
            run = Run.PRACTICE,
            noCamera = plan.steps.none { it is Step.Camera },
            offline = !online,
            backup = Backup.ON_PHONE,
        )
        end?.let {
            val r = runResult(plan, state, n)
            // need is not drawn at a practice end: practice has no pass mark (FR-69).
            return PracticeRunView.End(QuizResultState(header, right = r.correct, total = r.total, need = 0, practice = it))
        }
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> PracticeRunView.WatchPick(q.state)
            is QuizScreen.Pairs -> PracticeRunView.Match(q.state)
            null -> PracticeRunView.Loading // a camera step: S3 adds its view
        }
    }
}
