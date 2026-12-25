package ph.fslquest.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.first

/** lang (en, fil or ceb) is null until the user chooses; paused is null when the device decides (FR-10, FR-15, FR-17). */
data class SettingsRow(val lang: String?, val paused: Boolean?, val firstOpenDone: Boolean)

/** The settings, in DataStore: language, pause and first open only. */
class SettingsStore(context: Context) {
    private val store = storeFor(context)

    /** null until something is saved. */
    suspend fun get(): SettingsRow? {
        val p = store.data.first()
        return if (p.asMap().isEmpty()) null else SettingsRow(p[LANG]?.takeIf { it in LANGS }, p[PAUSED], p[FIRST_OPEN] ?: false)
    }

    /** Writes only the arguments that are not null. */
    suspend fun save(lang: String? = null, paused: Boolean? = null, firstOpenDone: Boolean? = null) {
        require(lang == null || lang in LANGS) { "lang must be one of $LANGS" }
        store.edit { p ->
            if (lang != null) p[LANG] = lang
            if (paused != null) p[PAUSED] = paused
            if (firstOpenDone != null) p[FIRST_OPEN] = firstOpenDone
        }
    }
}

private val LANGS = listOf("en", "fil", "ceb")
private val LANG = stringPreferencesKey("lang")
private val PAUSED = booleanPreferencesKey("paused")
private val FIRST_OPEN = booleanPreferencesKey("firstOpenDone")

// DataStore allows one instance per file in a process, so every SettingsStore of one file shares it.
private val stores = HashMap<String, DataStore<Preferences>>()

private fun storeFor(context: Context): DataStore<Preferences> {
    val file = context.applicationContext.preferencesDataStoreFile("settings")
    return synchronized(stores) {
        stores.getOrPut(file.path) {
            // A damaged file loses the language and the pause, but it was written, so this is no first open.
            PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { preferencesOf(FIRST_OPEN to true) }) { file }
        }
    }
}
