package ph.fslquest.remote

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.util.UUID

// Android pilot slice (S4-04; F-304, NFR-20): test-login send and public-key refusal against local Supabase.
class PilotClientTest {
    private data class StackEnv(val url: String, val key: String, val service: String)

    private fun requireStackEnv(): StackEnv {
        val url = System.getenv("FSLQ_SUPABASE_URL")?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        val key = System.getenv("FSLQ_SUPABASE_KEY")?.trim()?.takeIf { it.isNotEmpty() }
        val service = System.getenv("FSLQ_SERVICE_KEY")?.trim()?.takeIf { it.isNotEmpty() }
        assumeTrue("Local Supabase env vars are not set", url != null && key != null && service != null)
        return StackEnv(url!!, key!!, service!!)
    }

    @Test
    fun `pilot client - a test-login user sends one result and the server holds the row`() = runBlocking {
        val env = requireStackEnv()
        val client = PilotClient(env.url, env.key)
        try {
            val email = "pilot-${System.currentTimeMillis()}@example.test"
            val password = UUID.randomUUID().toString()
            val uid = client.signIn(email, password)
            assertTrue(
                "Expected UUID user id",
                Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)
                    .matches(uid),
            )

            val item = buildJsonObject {
                put("id", "lesson-alphabet-1")
                put("kind", "lesson")
                put("quiz", 4)
                put("stars", 2)
                put("points", 40)
                put("completed", true)
                put("quizPassed", true)
                put("signCheckPassed", false)
                put("passedAt", "2026-12-06T09:00:00.000Z")
            }
            val reply = client.sendOne(item)
            assertEquals(1, reply["saved"]?.jsonPrimitive?.int)

            val encodedUid = URLEncoder.encode(uid, StandardCharsets.UTF_8)
            val request = HttpRequest.newBuilder()
                .uri(URI.create("${env.url}/rest/v1/progress_best?user_id=eq.$encodedUid&select=*"))
                .header("apikey", env.service)
                .header("Authorization", "Bearer ${env.service}")
                .GET()
                .build()
            val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
            assertEquals(200, response.statusCode())

            val rows = Json.parseToJsonElement(response.body()).jsonArray
            assertEquals(1, rows.size)
            val row = rows[0].jsonObject
            assertEquals("lesson-alphabet-1", row["id"]?.jsonPrimitive?.content)
            assertEquals("lesson", row["kind"]?.jsonPrimitive?.content)
            assertEquals(4, row["quiz"]?.jsonPrimitive?.int)
            assertEquals(2, row["stars"]?.jsonPrimitive?.int)
            assertEquals(40, row["points"]?.jsonPrimitive?.int)
            assertEquals(true, row["completed"]?.jsonPrimitive?.boolean)
            assertEquals(true, row["quiz_passed"]?.jsonPrimitive?.boolean)
            assertEquals(false, row["sign_check_passed"]?.jsonPrimitive?.boolean)
        } finally {
            client.close()
        }
    }

    @Test
    fun `pilot client - the public key alone is refused by the function`() {
        val env = requireStackEnv()
        val request = HttpRequest.newBuilder()
            .uri(URI.create("${env.url}/rest/v1/rpc/sync_progress"))
            .header("apikey", env.key)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("""{"build":1,"items":[]}"""))
            .build()
        val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
        assertTrue(
            "Expected 401 or 403, got ${response.statusCode()}",
            response.statusCode() in setOf(401, 403),
        )
    }
}
