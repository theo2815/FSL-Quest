package ph.fslquest.app.features.progress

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
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.NextStep
import ph.fslquest.core.StopKind
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.cardStops
import ph.fslquest.core.courseStatus
import ph.fslquest.core.nextStep
import ph.fslquest.core.percent
import ph.fslquest.core.rules.Status
import ph.fslquest.core.totals
import ph.fslquest.data.Slots
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

/**
 * Progress (S2-26; F-183; FR-56, FR-58, FR-65), the twin of the website's createProgressHolder: the same numbers as the
 * quest maps, worked out by core from the stored best rows, saved runs and badges, and the next step as Home offers it.
 * The rules stay in core; this only gathers the facts and turns IDs into words.
 */
class ProgressViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<ProgressState?>(null)
    val state: StateFlow<ProgressState?> = _state
    private val _failed = MutableStateFlow(false)

    /** The stored facts could not be read: the failed card shows, never an empty or older screen. */
    val failed: StateFlow<Boolean> = _failed
    private var next: NextStep? = null
    private var offline = false

    init {
        viewModelScope.launch { c.online.collect { online -> offline = !online; _state.update { it?.copy(offline = offline) } } }
    }

    /** Reads the stored facts again each time Progress opens. */
    suspend fun load() {
        _failed.value = false
        if (tried { read() }) return
        _state.value = null
        _failed.value = true
    }

    private suspend fun read() {
        val content = c.content
        val ids = CARDS.flatMap { card -> cardStops(content, card).map { it.id } }
        val best = c.best.all()
        val runs = ids.filter { c.run.get(it) != null }.toSet()
        val camera = cameraSigns(content, c.kind)
        val badges = c.badges.all().map { it.id }.toSet()
        val n = nextStep(best, content, camera, c.numbers, runs)
        next = n
        val sum = totals(best, content)
        _state.value = ProgressState(
            backup = Backup.ON_PHONE,
            next = n?.let { Next(it.id, name(it), it.started) },
            done = if (best.isEmpty()) null else Done(
                stars = Of(sum.stars, sum.starsOf),
                points = sum.points,
                badges = Of(BadgeId.entries.count { it.key in badges }, BadgeId.entries.size),
                courses = CARDS.map { card ->
                    // Progress draws no locked course: a course not open yet is not started (FR-65).
                    val status = when (courseStatus(card, best, content, camera, c.numbers, runs)) {
                        Status.COMPLETED -> StopStatus.COMPLETED
                        Status.IN_PROGRESS -> StopStatus.IN_PROGRESS
                        else -> StopStatus.NOT_STARTED
                    }
                    CourseProgress(CourseId.valueOf(card.v.uppercase()), percent(card, best, content), status)
                },
                badgeList = BadgeId.entries.map { it to (it.key in badges) },
            ),
            offline = offline,
        )
    }

    /** A stop's name as Home and the quest map give it (a feature cannot use another feature's code). */
    private fun name(s: NextStep): String {
        val l = c.text.lang.code
        return when (s.kind) {
            StopKind.LESSON -> c.content.lessons[LessonId(s.id)]?.name?.get(l).orEmpty()
            StopKind.FINAL -> c.text.t(TextKeys.s10_final)
            StopKind.CHALLENGE -> c.text.t(TextKeys.s10_challenge_of, Slots.name to c.content.topics.values.firstOrNull { it.challenge.id.v == s.id }?.name?.get(l).orEmpty())
        }
    }

    fun onNext(nav: Nav) {
        val s = next ?: return
        when (s.kind) {
            StopKind.LESSON -> nav.lesson(LessonId(s.id))
            StopKind.CHALLENGE -> nav.challenge(ChallengeId(s.id))
            StopKind.FINAL -> nav.finalQuest(FinalQuestId(s.id))
        }
    }

    fun onOpenCourse(nav: Nav, id: CourseId) = nav.course(id.card())
    fun onCertificate(nav: Nav, id: CourseId) = nav.certificate(id.card())

    private fun CourseId.card() = CardId(name.lowercase())
    private val BadgeId.key get() = name.lowercase() // the stored badge ID: first, alpha, perfect, camera, health, quest
}
