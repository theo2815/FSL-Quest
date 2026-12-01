package ph.fslquest.data

import android.content.res.AssetManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A key of shared/text/. Only [TextKeys] (generated) makes one, so a key that does not exist does not compile. */
@JvmInline
value class TextKey internal constructor(val key: String)

/** The text language: the app's own setting, not the phone's. It changes only the written words; signs are always FSL. */
enum class Lang(val code: String) { EN("en"), FIL("fil"), CEB("ceb") }

/**
 * The app's words in one language, read from shared/text/ (one file per feature; a key lives in one file only).
 * The build copies the files into the app's assets. Rules both loaders follow: shared/rules/text-examples.json.
 */
class Text private constructor(private val lines: Map<String, Map<String, String>>, val lang: Lang) {
    /** The line of [key] in [lang], with its slots filled: `t(TextKeys.s01_title)`, `t(key, "name" to "Ana")`. */
    fun t(key: TextKey, vararg slots: Pair<String, Any>): String =
        fill(lines.getValue(key.key).getValue(lang.code), slots.toMap())

    /** The same words in another language. */
    fun inLang(lang: Lang) = Text(lines, lang)

    companion object {
        private val SLOT = Regex("""\{(\w+)\}""")

        /** Each {slot} is replaced once, left to right; a value is never filled again. A missing slot stays visible. */
        fun fill(line: String, slots: Map<String, Any> = emptyMap()): String =
            SLOT.replace(line) { m -> slots[m.groupValues[1]]?.toString() ?: m.value }

        /** Reads the text files, given as their JSON. */
        fun load(files: List<String>, lang: Lang = Lang.EN): Text {
            val lines = files.flatMap { Json.parseToJsonElement(it).jsonObject.entries }.associate { (key, entry) ->
                key to Lang.entries.associate { it.code to entry.jsonObject.getValue(it.code).jsonPrimitive.content }
            }
            return Text(lines, lang)
        }

        /** Reads every text file the build copied into the assets folder `text/`. */
        fun fromAssets(assets: AssetManager, lang: Lang = Lang.EN): Text =
            load(assets.list("text").orEmpty().filter { it.endsWith(".json") }
                .map { name -> assets.open("text/$name").bufferedReader().use { it.readText() } }, lang)
    }
}
