package ph.fslquest.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.fslquest.app.AppContainer
import ph.fslquest.app.tried
import ph.fslquest.data.Lang

/** A stored language word as a [Lang]; anything but en, fil or ceb (or nothing stored) opens in English (FR-15). */
fun langOf(word: String?): Lang = Lang.entries.firstOrNull { it.code == word } ?: Lang.EN

/**
 * A guest's Settings (S2-20; F-031, F-185; FR-17, FR-18, FR-125), the twin of the website's settings holder: no name,
 * results on this phone. A new text language is stored and changes the words at once; nothing else is touched.
 */
class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    // The language is the one MainActivity read from the store at start, or the one picked since.
    private val _state = MutableStateFlow(SettingsState(c.text.lang, Backup.ON_PHONE, accounts = c.accounts))
    val state: StateFlow<SettingsState> = _state
    private val _unsaved = MutableStateFlow<Lang?>(null)

    /** The language that could not be saved: the failed card shows, and its Try again saves this one. */
    val unsaved: StateFlow<Lang?> = _unsaved

    init {
        viewModelScope.launch { c.online.collect { online -> _state.update { it.copy(offline = !online) } } }
    }

    /** Saved first, so the words on screen never differ from what the next start reads. */
    suspend fun setLang(lang: Lang) {
        val saved = tried { c.settings.save(lang = lang.code) }
        _unsaved.value = if (saved) null else lang
        if (!saved) return
        c.text = c.text.inLang(lang)
        _state.update { it.copy(lang = lang) }
    }

    /** Pause motion (FR-10): the theme reduces motion while it is on. */
    suspend fun setPaused(paused: Boolean) {
        c.settings.save(paused = paused)
        c.paused = paused
    }
}
