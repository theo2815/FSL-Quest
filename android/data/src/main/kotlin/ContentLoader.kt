package ph.fslquest.data

import android.content.res.AssetManager
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ph.fslquest.core.BuildKind
import ph.fslquest.core.CameraEntry
import ph.fslquest.core.Card
import ph.fslquest.core.CardId
import ph.fslquest.core.Content
import ph.fslquest.core.Lesson
import ph.fslquest.core.LessonId
import ph.fslquest.core.Sign
import ph.fslquest.core.SignId
import ph.fslquest.core.Topic
import ph.fslquest.core.TopicId
import ph.fslquest.core.cameraSigns

/**
 * The content, read from shared/content/ (one file per sign, lesson, topic and card, and the camera list); the build
 * copies it into the assets folder `content/`. The same loader as the website's web/src/lib/data/content.ts.
 * A key a type lacks fails the load. A stored ID that is no longer in the content gives null, never an error (design § 3).
 */
object ContentLoader {
    // The highest content file version this loader reads; a newer file needs a newer app.
    private const val KNOWN_VERSION = 1
    private val json = Json { ignoreUnknownKeys = false }

    /** [files] maps a path under `content/` (such as `signs/sign-a.json`) to its JSON. */
    fun load(files: Map<String, String>, kind: BuildKind): Content {
        // Every file carries a version, which the types do not hold: check it, then decode the rest.
        val bodies = files.mapValues { (path, text) ->
            val obj = json.parseToJsonElement(text).jsonObject
            val version = obj.getValue("version").jsonPrimitive.int
            check(version <= KNOWN_VERSION) { "content: $path has version $version; this app reads up to $KNOWN_VERSION" }
            JsonObject(obj - "version")
        }
        fun <T> folder(name: String, s: KSerializer<T>) = bodies.filterKeys { it.startsWith("$name/") }.values.map { json.decodeFromJsonElement(s, it) }
        val all = Content(
            version = KNOWN_VERSION,
            signs = folder("signs", Sign.serializer()).associateBy { it.id },
            lessons = folder("lessons", Lesson.serializer()).associateBy { it.id },
            topics = folder("topics", Topic.serializer()).associateBy { it.id },
            cards = folder("cards", Card.serializer()).associateBy { it.id },
            camera = bodies["camera-list.json"]?.let { json.decodeFromJsonElement(ListSerializer(CameraEntry.serializer()), it.getValue("signs")) }.orEmpty(),
        )
        val on = cameraSigns(all, kind)
        return all.copy(camera = all.camera.filter { it.sign in on })
    }

    /** Reads the content the build copied into the assets folder `content/`. */
    fun fromAssets(assets: AssetManager, kind: BuildKind): Content {
        val paths = listOf("signs", "lessons", "topics", "cards").flatMap { dir ->
            assets.list("content/$dir").orEmpty().filter { it.endsWith(".json") }.map { "$dir/$it" }
        } + listOfNotNull("camera-list.json".takeIf { it in assets.list("content").orEmpty() })
        return load(paths.associateWith { p -> assets.open("content/$p").bufferedReader().use { it.readText() } }, kind)
    }
}

fun findSign(c: Content, id: SignId): Sign? = c.signs[id]
fun findLesson(c: Content, id: LessonId): Lesson? = c.lessons[id]
fun findTopic(c: Content, id: TopicId): Topic? = c.topics[id]
fun findCard(c: Content, id: CardId): Card? = c.cards[id]
