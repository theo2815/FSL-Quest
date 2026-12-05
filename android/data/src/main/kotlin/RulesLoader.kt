package ph.fslquest.data

import android.content.res.AssetManager
import kotlinx.serialization.json.Json
import ph.fslquest.core.Numbers

/** The numbers of shared/rules/numbers.json; the build copies only that file of shared/rules/ into the assets folder `rules/`. */
object RulesLoader {
    private val json = Json { ignoreUnknownKeys = false }

    fun numbers(json: String): Numbers = this.json.decodeFromString(Numbers.serializer(), json)

    fun numbersFromAssets(assets: AssetManager): Numbers =
        numbers(assets.open("rules/numbers.json").bufferedReader().use { it.readText() })
}
