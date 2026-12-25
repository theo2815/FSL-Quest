package ph.fslquest.app.features.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.tried
import ph.fslquest.core.CardId
import ph.fslquest.core.LessonId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.bestOf
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.signCheckLater
import ph.fslquest.data.Text
import ph.fslquest.data.findLesson

/** What Sign Check later shows; its camera screens are [CameraView]'s. [Refused]: it is not offered for this lesson. */
sealed interface SignCheckLaterView {
    data object Loading : SignCheckLaterView
    data object Missing : SignCheckLaterView
    data object Refused : SignCheckLaterView
}

/**
 * The Sign Check later state holder (S3-26a; FR-134, FR-32; F-191, F-228, F-268), the website's createSignCheckLaterHolder:
 * the camera-only run of a lesson whose quiz is passed and whose Sign Check is not. The run lives in memory only; a pass
 * merges into the lesson's best row, which never lowers its quiz fields. The rules stay in core.
 */
class SignCheckLaterViewModel(private val c: AppContainer, private val id: LessonId, private val text: Text = c.text) : ViewModel() {
    private val n = c.numbers
    private val _view = MutableStateFlow<SignCheckLaterView>(SignCheckLaterView.Loading)
    val view: StateFlow<SignCheckLaterView> = _view

    private val lesson = findLesson(c.content, id)

    /** The lesson's course, where Close and the end of the run lead; null for an unknown lesson. */
    val card: CardId? = lesson?.let { c.content.topics[it.topic]?.card }
    private val _done = MutableStateFlow<CardId?>(null)

    /** [card] once the last sign is over; the navigation graph then opens its quest map. */
    val done: StateFlow<CardId?> = _done

    private val camera = cameraSigns(c.content, c.kind)
    private var refused = false
    private var run: SavedRun? = null // in memory only: this run is never saved
    private var online = true
    private var gone = false // the run is left: no camera starts any more
    private var failed = false // the store could not be read or written: [StoreFailed] shows

    /** The one owner of the camera in this run (F-222): its screens' events go straight to it. */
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
        failed = !tried { open() }
        if (failed) run = null
    }

    /** On [StoreFailed]: reads the lesson's result again. */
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
        if (lesson == null || card == null) return // an ID anyone can send in an intent: no row is written for it
        if (!signCheckLater(c.best.get(id.v), lesson.signs.count { it in camera })) {
            refused = true // no camera starts and nothing is written
            return
        }
        val plan = buildPlan(Activity.LESSON, id.v, c.content, n, camera, c.rng, cameraOnly = true)
        run = SavedRun(plan, startRun(plan, c.clock.now()))
        beginCamera()
    }

    /** At a camera item: its first screen. Never once the run is left (FR-54). */
    private fun beginCamera() {
        val (plan, state) = run ?: return
        val at = plan.steps.getOrNull(state.index)
        if (at is Step.Camera && !gone) cameraRun.begin(at.signs)
    }

    /** A camera answer, saved before the next screen shows (NFR-40). An item that is over leads on even when a write failed:
     *  its camera screen is gone, and nothing else offers a way out. */
    private suspend fun onOutcome(o: CameraOutcome) {
        try {
            takeOutcome(o)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (o != CameraOutcome.ItemOver) throw e
        }
        if (o != CameraOutcome.ItemOver || gone) return
        if (run?.state?.phase == Phase.DONE) _done.value = card else beginCamera()
        render()
    }

    private suspend fun takeOutcome(o: CameraOutcome) {
        val note = outcomeNote(o)
        val sign = (o as? CameraOutcome.Passed)?.sign ?: (o as? CameraOutcome.Missed)?.sign
        if (note != null && sign != null) noteCameraSign(c, sign, note, c.clock.now())
        // Read only now: a Skip tapped while the note was being saved has moved the run on, and it stands (FR-45).
        val (plan, state) = run ?: return
        val after = afterOutcome(plan, state, o, c.clock.now())
        run = SavedRun(plan, after)
        // Only a pass changes the row, and the item's end saves again a pass whose own save failed. A skip writes nothing: a
        // failed write would bring its screen back, and the next skip would leave a second sign.
        if (o is CameraOutcome.Passed || o == CameraOutcome.ItemOver) c.best.save(id.v, bestOf(plan, after, n))
        if (o == CameraOutcome.ItemOver && after.phase == Phase.DONE) awardBadges(c, camera, after.savedAt)
    }

    /** Leaving the run: the camera goes off now. */
    fun close() {
        gone = true
        cameraRun.stop()
    }

    override fun onCleared() = close()

    private fun render() {
        _view.value = build()
    }

    private fun build(): SignCheckLaterView {
        if (lesson == null || card == null) return SignCheckLaterView.Missing
        if (failed) return StoreFailed
        if (refused) return SignCheckLaterView.Refused
        val (plan, state) = run ?: return SignCheckLaterView.Loading
        val header = Header(typed = lesson.name[text.lang.code], part = 2, offline = !online, noCamera = false, cameraOff = !cameraRun.cameraOn)
        return cameraView(CameraViewArgs(cameraRun, c.content, plan, state, header, text, n)) ?: SignCheckLaterView.Loading
    }
}
