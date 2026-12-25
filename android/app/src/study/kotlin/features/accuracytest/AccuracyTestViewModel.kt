package ph.fslquest.app.features.accuracytest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import ph.fslquest.app.AppContainer
import ph.fslquest.core.Intent as TryMark
import ph.fslquest.core.Outcome
import ph.fslquest.core.SignId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.tallyLines
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.SignChecker

/**
 * Test mode's holder (S3-30; FR-129, FR-54), the twin of the website's accuracytest.holder: one try at a time on a chosen
 * sign with a mark, and the answer's kind is counted in the study store. The camera is on only during a try. No Skip: this
 * is a study tool, not a lesson step, and Back always works.
 *
 * shortcut: the store's tiny file is read and written on the main thread, so a save never meets a count; move it off if it grows.
 */
class AccuracyTestViewModel(private val c: AppContainer, private val store: AccuracyTestStore) : ViewModel() {
    private val _state = MutableStateFlow(
        AccuracyTestState(
            View.IDLE,
            cameraSigns(c.content, c.kind).mapIndexed { i, id -> SignChoice(id, c.content.signs.getValue(id).meaning[c.text.lang.code], chosen = i == 0) },
            TryMark.CORRECT,
        ),
    )
    val state: StateFlow<AccuracyTestState> = _state
    private var trying: Job? = null
    private var running: SignChecker? = null

    init {
        stored { it.copy(lines = tallyLines(store.read())) }
    }

    /** The sign and the mark are fixed while a try runs, so the result always belongs to the choice on screen. */
    private fun choosing() = _state.value.view.let { it == View.IDLE || it == View.RESULT }

    /** Work of the store; when it fails, one plain line, and the counts stay as they were. */
    private fun stored(work: (AccuracyTestState) -> AccuracyTestState) = try {
        _state.value = work(_state.value.copy(savedName = null, failed = false))
    } catch (_: AccuracyStoreException) {
        _state.update { it.copy(savedName = null, failed = true) }
    }

    private fun choose(change: (AccuracyTestState) -> AccuracyTestState) {
        if (choosing()) _state.update { change(it).copy(outcome = null, savedName = null, failed = false) }
    }

    fun onPickSign(id: SignId) = choose { s -> s.copy(signs = s.signs.map { it.copy(chosen = it.id == id) }) }

    fun onIntent(mark: TryMark) = choose { it.copy(intent = mark) }

    /** The phone did not allow the camera: nothing was counted. */
    fun onRefused() = choose { it.copy(view = View.PROBLEM) }

    fun onTry() {
        val sign = _state.value.signs.find { it.chosen }?.id ?: return
        if (!choosing()) return
        val mark = _state.value.intent
        choose { it.copy(view = View.TRYING) }
        trying = viewModelScope.launch {
            val outcome = try {
                when (ask(sign)) {
                    CheckAnswer.Matched -> Outcome.MATCHED
                    is CheckAnswer.NotMatched -> Outcome.NOT_MATCHED
                    is CheckAnswer.CannotSee -> Outcome.CANT_SEE
                }
            } catch (_: Exception) {
                ensureActive() // else stop() ended the try, and the screen is as it left it
                // The camera did not start or the try broke off: nothing is counted.
                _state.update { it.copy(view = View.PROBLEM) }
                return@launch
            }
            _state.update { it.copy(view = View.IDLE) } // stays so when the count cannot be written
            stored { it.copy(view = View.RESULT, outcome = outcome, lines = tallyLines(store.add(sign.v, mark, outcome))) }
        }
    }

    private suspend fun ask(sign: SignId): CheckAnswer {
        val checker = c.checker()
        running = checker
        val unlisten = checker.onCamera { _state.update { it.copy(tooDark = checker.tooDark) } }
        try {
            withTimeout(c.numbers.signCheck.loadLimitSeconds * 1000L) { checker.start() }
            return checker.tryOnce(sign, c.numbers.signCheck.tryWindowSeconds * 1000L)
        } finally {
            cameraOff(checker) // whatever the answer (FR-54). Its own: a stopped try can end late, with the next one running.
            unlisten() // after the stop, which ends the dark message too
        }
    }

    private fun cameraOff(checker: SignChecker?) {
        try {
            checker?.stop()
        } catch (_: Exception) { // a camera that closes badly never ends the app, as CameraRun
        }
    }

    /** The screen is left or turned: the camera goes off now, and the try that ran counts nothing. */
    fun stop() {
        trying?.cancel()
        cameraOff(running)
        _state.update { if (it.view == View.TRYING) it.copy(view = View.IDLE) else it }
    }

    override fun onCleared() = stop()

    private fun today() = c.clock.now().take(10)

    fun onSave() = stored { it.copy(savedName = store.saveFile(today()).name) }

    fun onClear() = stored { it.copy(savedName = store.saveAndClear(today()).name, lines = emptyList(), outcome = null) }
}
