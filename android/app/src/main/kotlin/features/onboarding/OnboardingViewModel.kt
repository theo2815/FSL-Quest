package ph.fslquest.app.features.onboarding

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ph.fslquest.app.AppContainer
import ph.fslquest.data.Lang

/**
 * The first open (S2-20; F-027, F-077; FR-01, FR-15, FR-16), the twin of the website's onboarding holder: the language
 * picked is stored and changes the words at once; "Start learning" as a guest marks the first open done.
 */
class OnboardingViewModel(private val c: AppContainer) : ViewModel() {
    // Never offline: that state only says Log in needs the internet, and S2 has no Log in (as on the website).
    val state: StateFlow<WelcomeState> = MutableStateFlow(WelcomeState(offline = false, accounts = c.accounts))

    suspend fun pick(lang: Lang) {
        c.text = c.text.inLang(lang)
        c.settings.save(lang = lang.code)
    }

    suspend fun startAsGuest() = c.settings.save(firstOpenDone = true)
}
