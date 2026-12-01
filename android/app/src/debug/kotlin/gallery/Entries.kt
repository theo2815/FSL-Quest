package ph.fslquest.app.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.ui.gallery.IconGallery

// What the gallery shows (UB-10). Kotlin cannot find files by name, so each new file adds one line to a list below;
// GalleryListTest fails when a *Gallery.kt or *Samples.kt file is not listed.

/** Hands a screen's event its callback: `onStart = on("onStart")`. In the gallery it opens the state `leads` names. */
typealias On = (event: String) -> () -> Unit

/** One drawn state of a screen: its mockup state (`scr-09a`), where each event of the screen leads (a mockup state, or null), and the screen drawn with it. */
class Sample(val mockup: String, val leads: Map<String, String?> = emptyMap(), val draw: @Composable (text: Text, on: On) -> Unit)

/** A screen's sample file: `val homeSamples = Samples("FSLQ-SAMPLE", listOf(Sample(mockup = "scr-09a") { text, on -> ... }))`.
 *  The marker is data, so tools/no_samples.py finds it in any build that took a sample in. */
class Samples(val marker: String, val list: List<Sample>)

enum class Kind { UI, SCREEN, FIXTURE }

class Entry(
    val path: String,
    val kind: Kind,
    val title: String,
    /** The screen ID (SCR-09) of a screen sample. */
    val screen: String? = null,
    val leads: Map<String, String?> = emptyMap(),
    val draw: @Composable (text: Text, on: On) -> Unit,
)

/** A ui piece's entry; the app hands it the words, since :ui cannot see :data. */
fun piece(name: String, draw: @Composable (text: Text) -> Unit) = Entry("ui/$name", Kind.UI, name, draw = { text, _ -> draw(text) })

/** Every ui piece: android/ui/src/debug/kotlin/gallery/<Piece>Gallery.kt. One line per piece. */
val pieces: List<Entry> = listOf(
    piece("Icon") { IconGallery() },
)

/** Every screen's sample file: android/app/src/debug/kotlin/features/<feature>/<Name>Samples.kt. One line per file. */
val sampleFiles: List<Samples> = listOf()

val entries: List<Entry> = pieces + sampleFiles.flatMap { file ->
    file.list.map { s ->
        val screen = Regex("""^scr-(\d+)""").find(s.mockup)!!.groupValues[1].let { "SCR-$it" }
        Entry("screen/${s.mockup}", Kind.SCREEN, "$screen ${s.mockup}", screen, s.leads, s.draw)
    }
}
