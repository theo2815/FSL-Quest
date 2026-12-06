package ph.fslquest.app

import androidx.navigation.NavController
import kotlinx.serialization.Serializable
import ph.fslquest.core.LessonId

// The app's addresses. They carry IDs only (F-039, F-076); each feature opens another through Nav, never directly.

/** The first open's text-language choice (SCR-01), then Welcome (SCR-02); both leave the back stack at Home (S2-20). */
@Serializable
data object LanguageRoute

@Serializable
data object WelcomeRoute

/** Home. Until S2-22 it shows the start page. */
@Serializable
data object HomeRoute

@Serializable
data object SettingsRoute

/** The privacy notice, read only (SCR-03): its sign-up version comes with accounts (S4). */
@Serializable
data object PrivacyRoute

/** A lesson run, by its lesson ID. Its screen is registered by sessionGraph (S2-15b). */
@Serializable
data class LessonRoute(val id: String)

/** How a screen moves on: the website's Nav in web/src/routes/wiring.ts. */
class Nav(private val controller: NavController, private val finish: () -> Unit) {
    fun lesson(id: LessonId) = controller.navigate(LessonRoute(id.v))
    fun language() = controller.navigate(LanguageRoute)
    fun welcome() = controller.navigate(WelcomeRoute) { launchSingleTop = true }
    fun settings() = controller.navigate(SettingsRoute) { launchSingleTop = true }
    fun privacy() = controller.navigate(PrivacyRoute) { launchSingleTop = true }

    /** Home with nothing under it: Back from Home leaves the app, never back to the first open's screens or a tab. */
    fun home() = controller.navigate(HomeRoute) {
        popUpTo(controller.graph.id) { inclusive = true }
        launchSingleTop = true
    }

    /** Pops one entry, or leaves the app when the start screen is the last one. */
    fun back() {
        if (controller.previousBackStackEntry == null) finish() else controller.popBackStack()
    }
}
