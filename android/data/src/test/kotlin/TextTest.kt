package ph.fslquest.data

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The loader gives what shared/rules/text-examples.json says both loaders must give (NFR-36). */
class TextTest {
    private val shared = File("../../shared")
    private val examples = Json.parseToJsonElement(File(shared, "rules/text-examples.json").readText()).jsonObject
    private val text = Text.load(File(shared, "text").listFiles { f -> f.extension == "json" }!!.map { it.readText() })

    @Test
    fun lookupGivesTheLineOfTheExamples() {
        val lookups = examples.getValue("lookup").jsonArray.map { it.jsonObject }
        assertTrue(lookups.isNotEmpty())
        for (x in lookups) {
            val lang = Lang.entries.single { it.code == x.str("lang") }
            assertEquals(x.toString(), x.str("expect"), text.inLang(lang).t(TextKey(x.str("key"))))
        }
    }

    @Test
    fun fillGivesTheLineOfTheExamples() {
        val fills = examples.getValue("fill").jsonArray.map { it.jsonObject }
        assertTrue(fills.isNotEmpty())
        for (x in fills) {
            val slots = x.getValue("slots").jsonObject.mapValues { (_, v) -> v.jsonPrimitive.intOrNull ?: v.jsonPrimitive.content }
            assertEquals(x.toString(), x.str("expect"), Text.fill(x.str("line"), slots))
        }
    }

    @Test
    fun theLanguageChangesOnlyTheWords() {
        assertEquals(Lang.EN, text.lang)
        assertEquals(Lang.CEB, text.inLang(Lang.CEB).lang)
        assertEquals(text.t(TextKeys.brand), text.inLang(Lang.FIL).t(TextKeys.brand))
    }

    private fun JsonObject.str(name: String) = getValue(name).jsonPrimitive.content
}
