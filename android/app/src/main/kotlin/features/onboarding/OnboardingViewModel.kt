package ph.fslquest.app.features.onboarding

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ph.fslquest.app.AppContainer
import ph.fslquest.app.tried
import ph.fslquest.data.Lang

/**
 * The first open (S2-20; F-027, F-077; FR-01, FR-15, FR-16), the twin of the website's onboarding holder: the language
 * picked is stored and changes the words at once; "Start learning" as a guest marks the first open done.
 */
class OnboardingViewModel(private val c: AppContainer) : ViewModel() {
    // Never offline: that state only says Log in needs the internet, and S2 has no Log in (as on the website).
    val state: StateFlow<WelcomeState> = MutableStateFlow(WelcomeState(offline = false, accounts = c.accounts))

    private val _unsaved = MutableStateFlow<Lang?>(null)

    /** The language that could not be saved: the failed card shows, and its Try again saves this one. */
    val unsaved: StateFlow<Lang?> = _unsaved
    private val _notStarted = MutableStateFlow(false)

    /** "Start learning" could not be saved: the failed card shows, and its Try again starts again. */
    val notStarted: StateFlow<Boolean> = _notStarted

    /** Saved first, so the words on screen never differ from what the next start reads. False when it could not be saved. */
    suspend fun pick(lang: Lang): Boolean {
        val saved = tried { c.settings.save(lang = lang.code) }
        _unsaved.value = if (saved) null else lang
        if (saved) c.text = c.text.inLang(lang)
        return saved
    }

    /** False when it could not be saved. */
    suspend fun startAsGuest(): Boolean = tried { c.settings.save(firstOpenDone = true) }.also { _notStarted.value = !it }
}
