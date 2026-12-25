package ph.fslquest.app.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
import ph.fslquest.app.tried
import ph.fslquest.core.CardId
import ph.fslquest.core.LessonId
import ph.fslquest.core.NextStep
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.cardUnlocked
import ph.fslquest.core.nextStep
import ph.fslquest.core.rules.Status
import ph.fslquest.core.signCheckLater
import ph.fslquest.core.stopStatus
import ph.fslquest.data.Slots
import ph.fslquest.data.TextKeys

/**
 * The quest map (S2-22; F-010, F-021, F-067, F-084; FR-24, FR-25), the twin of the website's quest map holder: one
 * course's stops in order with their marks, what opens a locked one, and the next step in this course. The rules stay in core.
 */
class QuestMapViewModel(private val c: AppContainer, private val card: CardId) : ViewModel() {
    private val stops = cardStops(c.content, card)
    private val _state = MutableStateFlow<QuestMapState?>(null)
    val state: StateFlow<QuestMapState?> = _state
    private val _failed = MutableStateFlow(false)

    /** The stored facts could not be read: the failed card shows, never an empty or older screen. */
    val failed: StateFlow<Boolean> = _failed
    private var facts: Facts? = null
    private var next: NextStep? = null
    private var offline = false

    init {
        viewModelScope.launch { c.online.collect { online -> offline = !online; _state.update { it?.copy(offline = offline) } } }
    }

    private fun status(id: String, f: Facts) = stopStatus(id, f.best, c.content, f.camera, c.numbers, f.runs)

    /** False when the card is not one the content has, or is still locked: there is no map to show, Home says what opens it. */
    suspend fun load(): Boolean {
        _failed.value = false
        var open = true
        if (!tried { open = read() }) {
            _state.value = null
            _failed.value = true
        }
        return open
    }

    private suspend fun read(): Boolean {
        val f = loadFacts(c)
        if (!cardUnlocked(card, f.best, c.content, c.numbers)) return false
        val n = nextStep(f.best, c.content, f.camera, c.numbers, f.runs, listOf(card))
        facts = f
        next = n
        val text = c.text
        _state.value = QuestMapState(
            course = card.course(),
            firstVisit = f.best.isEmpty(),
            backup = Backup.ON_PHONE,
            next = text.nextWords(c.content, n),
            stops = stops.mapIndexed { i, s ->
                val st = status(s.id, f)
                // A Final Quest waits for every step above it; any other stop for the one before it.
                val opens = when {
                    s.kind == StopKind.FINAL -> text.t(TextKeys.s10_opens_all)
                    i > 0 -> text.t(TextKeys.s10_opens_after, Slots.name to text.stopName(c.content, stops[i - 1]))
                    else -> null
                }
                Stop(s.id, text.stopName(c.content, s), s.kind, st.stop(), next = n?.id == s.id, opens = if (st == Status.LOCKED) opens else null,
                    signCheck = s.kind == StopKind.LESSON && signCheckLater(f.best[s.id], c.content.lessons[LessonId(s.id)]?.signs?.count { it in f.camera } ?: 0))
            },
            offline = offline,
        )
        return true
    }

    fun onNext(nav: Nav) {
        next?.let { nav.open(it.id, it.kind) }
    }

    /** A locked stop does nothing; an open one opens by its kind. */
    fun onOpenStop(nav: Nav, id: String) {
        val f = facts ?: return
        val s = stops.firstOrNull { it.id == id } ?: return
        if (status(id, f) != Status.LOCKED) nav.open(s.id, s.kind)
    }

    /** The camera-only run of a lesson (FR-134); SignCheckRoute refuses one that is not offered. */
    fun onSignCheckLater(nav: Nav, id: String) {
        if (stops.any { it.id == id && it.kind == StopKind.LESSON }) nav.signCheck(LessonId(id))
    }
}
