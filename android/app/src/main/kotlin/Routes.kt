package ph.fslquest.app

import androidx.navigation.NavController
import kotlinx.serialization.Serializable
import ph.fslquest.core.LessonId

// The app's addresses. They carry IDs only (F-039, F-076); each feature opens another through Nav, never directly.

/** The start screen's address. */
@Serializable
data object Start

/** A lesson run, by its lesson ID. Its screen is registered by sessionGraph (S2-15b). */
@Serializable
data class LessonRoute(val id: String)

/** How a screen moves on: the website's Nav in web/src/routes/wiring.ts. */
class Nav(private val controller: NavController, private val finish: () -> Unit) {
    fun lesson(id: LessonId) = controller.navigate(LessonRoute(id.v))

    /** Pops one entry, or leaves the app when the start screen is the last one. */
    fun back() {
        if (controller.previousBackStackEntry == null) finish() else controller.popBackStack()
    }
}
