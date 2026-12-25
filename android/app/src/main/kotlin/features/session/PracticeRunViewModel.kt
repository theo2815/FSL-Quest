package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.tried
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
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

/** The screen a practice set shows: the website's PracticeRunView. Its camera screens are [CameraView]'s.
 *  [Refused]: a locked or unknown lesson, back to Practice. */
sealed interface PracticeRunView {
    data object Loading : PracticeRunView
    data object Empty : PracticeRunView
    data object Refused : PracticeRunView
    data class WatchPick(val state: WatchPickState) : PracticeRunView
    data class Match(val state: MatchState) : PracticeRunView
    data class End(val state: QuizResultState) : PracticeRunView
}

/**
 * The practice run state holder (S2-26, S3-25b; F-037, F-048, F-183, F-187, F-217; FR-45, FR-54, FR-66 to FR-69), the website's
 * createPracticeRunHolder: it plays one practice set with core's engine. A set is never saved and never writes a best
 * row: closing it and coming back starts a new set, and a saved lesson run stays as it was. Each answer updates the
 * sign's note, so a miss joins "Review my mistakes" and a right answer takes the sign out.
 * Its camera items follow its questions, and a camera answer updates the sign's note alone.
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
    private var gone = false // the set is left: no camera starts any more
    private var failed = false // the store could not be read or written: [StoreFailed] shows

    /** The one owner of the camera in this set (F-222): its screens' events go straight to it. */
    val cameraRun = CameraRun(c.checker, n, Activity.PRACTICE, viewModelScope, c.stopCamera, ::onOutcome)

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

    // A stored note is outside input: one whose sign is in no lesson takes no place in the mistakes.
    private suspend fun knownNotes() = c.notes.all().filter { it.sign in inLessons }

    private suspend fun load() {
        failed = !tried { start() }
        if (failed) run = null
    }

    /** On [StoreFailed]: starts the set again. */
    fun tryAgain() {
        if (!failed) return
        failed = false
        render()
        viewModelScope.launch {
            load()
            render()
        }
    }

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

    private suspend fun practiceEnd(): PracticeEnd {
        val after = mistakeSet(knownNotes(), n)
        return PracticeEnd(cleared = before.count { it !in after }, left = after.size)
    }

    /** At a camera item: its first screen. Never once the set is left (FR-54). */
    private fun beginCamera() {
        val (plan, state) = run ?: return
        val at = plan.steps.getOrNull(state.index)
        if (state.phase == Phase.CAMERA && at is Step.Camera && !gone) cameraRun.begin(at.signs)
    }

    /** A camera answer: the sign's note is saved before the next screen shows (NFR-40), and nothing else is (F-187). An
     *  item whose end could not be read opens again, so Close and "Skip for now" stay on screen. */
    private suspend fun onOutcome(o: CameraOutcome) {
        try {
            takeOutcome(o)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (o != CameraOutcome.ItemOver) throw e
            cameraRun.reset() // the camera never comes back on by itself: it is asked for again (FR-54)
        }
        if (o == CameraOutcome.ItemOver) beginCamera()
        if (o == CameraOutcome.ItemOver || end != null) render()
    }

    private suspend fun takeOutcome(o: CameraOutcome) {
        val note = outcomeNote(o)
        val sign = (o as? CameraOutcome.Passed)?.sign ?: (o as? CameraOutcome.Missed)?.sign
        if (note != null && sign != null) noteCameraSign(c, sign, note, c.clock.now())
        // Read only now: a Skip tapped while the note was being saved has moved the run on, and it stands (FR-45).
        val (plan, state) = run ?: return
        val after = afterOutcome(plan, state, o, c.clock.now())
        // A skip of the last item is already past it, so the end is read here: a failed read leaves the set at the item.
        if (after.phase == Phase.DONE) end = practiceEnd()
        run = SavedRun(plan, after)
    }

    /** Leaving the set: the camera goes off now. */
    fun close() {
        gone = true
        cameraRun.stop()
    }

    override fun onCleared() = close()

    private fun step(f: suspend (SavedRun) -> Unit) {
        val r = run ?: return
        if (busy || end != null) return
        busy = true
        viewModelScope.launch {
            try {
                tried { f(r) } // the run moves only once all is saved and read: else the question stays, and the tap can be made again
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

    /** Next on the last question opens the first camera item, or ends the set: settleQuiz says it was the last one. */
    fun next() = step { (plan, state) ->
        val now = c.clock.now()
        val settled = settleQuiz(plan, state, null, n, now)
        if (settled === state) {
            run = SavedRun(plan, advance(plan, state, RunEvent.Next, now))
        } else if (cameraAfterQuiz(plan, settled)) {
            run = SavedRun(plan, advance(plan, settled, RunEvent.Next, now))
            beginCamera()
        } else {
            end = practiceEnd()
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
        if (failed) return StoreFailed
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
        cameraView(CameraViewArgs(cameraRun, c.content, plan, state, header.copy(cameraOff = !cameraRun.cameraOn), text, n))?.let { return it }
        end?.let {
            val r = runResult(plan, state, n)
            // need is not drawn at a practice end: practice has no pass mark (FR-69).
            return PracticeRunView.End(QuizResultState(header, right = r.correct, total = r.total, need = 0, practice = it))
        }
        return when (val q = quizView(c.content, plan, state, board, header, text)) {
            is QuizScreen.Pick -> PracticeRunView.WatchPick(q.state)
            is QuizScreen.Pairs -> PracticeRunView.Match(q.state)
            null -> _view.value // an item just ended: its last screen stays until the next one begins or the end is read
        }
    }
}
