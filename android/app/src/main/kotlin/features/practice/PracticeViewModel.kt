package ph.fslquest.app.features.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
import ph.fslquest.app.tried
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.mistakeSet
import ph.fslquest.core.practiceInput
import ph.fslquest.core.practiceLessons
import ph.fslquest.core.signCheckLater

/**
 * The Practice list (S2-26; F-023, F-066, F-183; FR-66, FR-67, FR-68), the twin of the website's createPracticeHolder:
 * the open lessons to replay, played or not, and how many signs wait in "Review my mistakes". The rules stay in core;
 * this only gathers the facts and turns IDs into words. A set itself is played by PracticeRunViewModel, at its own address.
 */
class PracticeViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<PracticeState?>(null)
    val state: StateFlow<PracticeState?> = _state
    private val _failed = MutableStateFlow(false)

    /** The stored facts could not be read: the failed card shows, never an empty or older screen. */
    val failed: StateFlow<Boolean> = _failed
    private var offline = false

    init {
        viewModelScope.launch { c.online.collect { online -> offline = !online; _state.update { it?.copy(offline = offline) } } }
    }

    /** Reads the stored facts again each time Practice opens, so a set just played shows at once. */
    suspend fun load() {
        _failed.value = false
        if (tried { read() }) return
        _state.value = null
        _failed.value = true
    }

    private suspend fun read() {
        val best = c.best.all()
        val (lessons, unlocked) = practiceInput(c.content, best, c.numbers)
        val cam = cameraSigns(c.content, c.kind)
        val known = lessons.values.flatten().toSet()
        val l = c.text.lang.code
        _state.value = PracticeState(
            backup = Backup.ON_PHONE,
            // A stored note is outside input: one whose sign is in no lesson takes no place in the mistakes.
            mistakes = mistakeSet(c.notes.all().filter { it.sign in known }, c.numbers).size,
            lessons = practiceLessons(lessons, unlocked, best).map { Replay(it.id, c.content.lessons[it.id]?.name?.get(l).orEmpty(), it.stars) },
            someLocked = unlocked.size < lessons.size,
            offline = offline,
            signCheck = unlocked.filter { signCheckLater(best[it.v], lessons[it]?.count { s -> s in cam } ?: 0) }
                .map { SignCheckItem(it, c.content.lessons[it]?.name?.get(l).orEmpty()) },
        )
    }

    fun onReview(nav: Nav) = nav.practiceRun(PracticeKind.MISTAKES)
    fun onShuffle(nav: Nav) = nav.practiceRun(PracticeKind.SHUFFLE)
    fun onReplay(nav: Nav, id: LessonId) = nav.practiceRun(PracticeKind.LESSON, id)
    fun onSignCheckLater(nav: Nav, id: LessonId) = nav.signCheck(id)
}
