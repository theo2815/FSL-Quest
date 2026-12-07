package ph.fslquest.remote

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Test-only pilot Supabase client (S4-04; F-304, F-318). Never shipped in src/main.
class PilotClient(url: String, key: String) {
    private val client = createSupabaseClient(supabaseUrl = url, supabaseKey = key) {
        install(Auth) {
            sessionManager = MemorySessionManager()
            codeVerifierCache = MemoryCodeVerifierCache()
            autoLoadFromStorage = false
            autoSaveToStorage = false
            alwaysAutoRefresh = false
        }
        install(Postgrest)
    }

    suspend fun signIn(email: String, password: String): String {
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return checkNotNull(client.auth.currentUserOrNull()?.id) { "Sign-in returned no user id" }
    }

    suspend fun sendOne(item: JsonObject): JsonObject {
        val params = buildJsonObject {
            put("build", 1)
            put("items", buildJsonArray { add(item) })
        }
        return client.postgrest.rpc("sync_progress", params).decodeAs<JsonObject>()
    }

    suspend fun close() {
        client.close()
    }
}
