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
import ph.fslquest.core.CARDS
import ph.fslquest.core.CardId
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.Content
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.NextStep
import ph.fslquest.core.SignId
import ph.fslquest.core.Stop as CardStop
import ph.fslquest.core.StopKind
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.cardStops
import ph.fslquest.core.courseStatus
import ph.fslquest.core.nextStep
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.Status
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

/** The stored facts Home and a quest map read: the best rows, the stops with a saved run, the build's camera list. */
internal data class Facts(val best: Map<String, Best>, val runs: Set<String>, val camera: Set<SignId>)

internal suspend fun loadFacts(c: AppContainer): Facts {
    val ids = CARDS.flatMap { card -> cardStops(c.content, card).map { it.id } }
    return Facts(c.best.all(), ids.filter { c.run.get(it) != null }.toSet(), cameraSigns(c.content, c.kind))
}

/** A stop's name in the text language: a lesson's own, a Challenge by its topic, the Final Quest. */
internal fun Text.stopName(c: Content, s: CardStop): String = when (s.kind) {
    StopKind.LESSON -> c.lessons[LessonId(s.id)]?.name?.get(lang.code).orEmpty()
    StopKind.FINAL -> t(TextKeys.s10_final)
    StopKind.CHALLENGE -> t(TextKeys.s10_challenge_of, Slots.name to c.topics.values.firstOrNull { it.challenge.id.v == s.id }?.name?.get(lang.code).orEmpty())
}

internal fun Text.nextWords(c: Content, n: NextStep?): Next? = n?.let { Next(it.id, stopName(c, CardStop(it.id, it.kind)), it.started) }

/** Opens a stop by its kind, never by its name (F-021). */
internal fun Nav.open(id: String, kind: StopKind) = when (kind) {
    StopKind.LESSON -> lesson(LessonId(id))
    StopKind.CHALLENGE -> challenge(ChallengeId(id))
    StopKind.FINAL -> finalQuest(FinalQuestId(id))
}

// The screens' own names for a card and a status, which follow the content's and core's one to one.
internal fun CardId.course() = CourseId.valueOf(v.uppercase())
internal fun CourseId.card() = CardId(name.lowercase())
internal fun Status.stop() = StopStatus.valueOf(name)

/**
 * Home (S2-22; F-010, F-067, F-069, F-183; FR-22, FR-23, FR-24, FR-125), the twin of the website's home holder: the four
 * courses and the next step, worked out by core from the stored best rows and saved runs. The rules stay in core; this
 * only gathers the facts and turns IDs into words.
 */
class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<HomeState?>(null)
    val state: StateFlow<HomeState?> = _state
    private val _failed = MutableStateFlow(false)

    /** The stored facts could not be read: the failed card shows, never an empty or older screen. */
    val failed: StateFlow<Boolean> = _failed
    private var next: NextStep? = null
    private var offline = false

    init {
        viewModelScope.launch { c.online.collect { online -> offline = !online; _state.update { it?.copy(offline = offline) } } }
    }

    /** Reads the stored facts again: each time Home opens, so a lesson just played shows at once. */
    suspend fun load() {
        _failed.value = false
        if (tried { read() }) return
        _state.value = null
        _failed.value = true
    }

    private suspend fun read() {
        val (best, runs, camera) = loadFacts(c)
        val n = nextStep(best, c.content, camera, c.numbers, runs)
        next = n
        _state.value = HomeState(
            firstVisit = best.isEmpty(),
            backup = Backup.ON_PHONE,
            next = c.text.nextWords(c.content, n),
            courses = CARDS.map { HomeCourse(it.course(), courseStatus(it, best, c.content, camera, c.numbers, runs).stop(), current = n?.card == it) },
            offline = offline,
        )
    }

    fun onNext(nav: Nav) {
        next?.let { nav.open(it.id, it.kind) }
    }

    fun onOpenCourse(nav: Nav, course: CourseId) = nav.course(course.card())
}
